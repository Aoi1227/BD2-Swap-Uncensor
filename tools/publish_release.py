"""Verify an APK and, after approval, publish it as a GitHub Release."""

import argparse
import json
import os
from pathlib import Path
import re
import subprocess
import sys
from urllib.error import HTTPError
from urllib.parse import urlencode, urlsplit
from urllib.request import Request, urlopen

from verify_release_apk import verify

REPOSITORY = "Aoi1227/BD2-Swap-Uncensor"
API = f"https://api.github.com/repos/{REPOSITORY}"


def git(*args):
    return subprocess.run(["git", *args], check=True, capture_output=True, text=True, encoding="utf-8").stdout


def credentials():
    token = os.environ.get("GH_TOKEN")
    if not token:
        result = subprocess.run(
            ["git", "-c", "credential.helper=manager", "credential", "fill"],
            input="protocol=https\nhost=github.com\n\n", capture_output=True, text=True, check=True,
            env={**os.environ, "GIT_TERMINAL_PROMPT": "0", "GCM_INTERACTIVE": "Never"},
        )
        token = next((line.removeprefix("password=") for line in result.stdout.splitlines()
                      if line.startswith("password=")), "")
    if not re.fullmatch(r"[A-Za-z0-9_.-]+", token):
        raise ValueError("A valid GitHub credential is required")
    return token


def request(token, route, method="GET", body=None):
    headers = {"Authorization": f"Bearer {token}", "Accept": "application/vnd.github+json",
               "User-Agent": "BD2 release publisher", "Content-Type": "application/json"}
    data = json.dumps(body, ensure_ascii=False).encode("utf-8") if body is not None else None
    try:
        with urlopen(Request(API + route, data=data, headers=headers, method=method), timeout=30) as response:
            return json.load(response)
    except HTTPError as failure:
        raise ValueError(f"GitHub {method} {route} returned HTTP {failure.code}") from None


def upload(token, release, apk, content_type="application/vnd.android.package-archive"):
    endpoint = release["upload_url"].split("{", 1)[0]
    parsed = urlsplit(endpoint)
    expected = f"/repos/{REPOSITORY}/releases/{release['id']}/assets"
    if parsed.scheme != "https" or parsed.netloc != "uploads.github.com" or parsed.path != expected:
        raise ValueError("Unexpected GitHub upload endpoint")
    config = f'header = "Authorization: Bearer {token}"\n'
    result = subprocess.run(
        ["curl", "--config", "-", "--fail-with-body", "--silent", "--show-error",
         "--connect-timeout", "20", "--max-time", "600", "--header", "Expect:",
         "--header", "Accept: application/vnd.github+json",
         "--header", "Content-Type: " + content_type,
         "--request", "POST", "--upload-file", str(apk), endpoint + "?" + urlencode({"name": apk.name})],
        input=config, capture_output=True, encoding="utf-8", check=True,
    )
    return json.loads(result.stdout)


def publish(apk, version, notes, digest):
    if subprocess.run(["git", "diff", "--quiet", "HEAD", "--", "app"]).returncode:
        raise ValueError("Commit the app source before publishing")
    head = git("rev-parse", "HEAD").strip()
    token = credentials()
    if request(token, "/git/ref/heads/main")["object"]["sha"] != head:
        raise ValueError("Push the verified source commit to main before publishing")
    tag = f"v{version}"
    release = next((item for item in request(token, "/releases?per_page=100")
                    if item["tag_name"] == tag), None)
    body = f"{notes.rstrip()}\n\nAPK SHA-256 `{digest}`\n"
    if release is None:
        release = request(token, "/releases", "POST", {
            "tag_name": tag, "target_commitish": head, "name": f"BD2 Swap & Uncensor {version}",
            "body": body, "draft": True, "prerelease": False,
        })
    if not release["draft"] or release["target_commitish"] != head:
        raise ValueError("The requested release is public or its draft points to a different commit")
    assets = release["assets"]
    if any(asset["name"] != apk.name for asset in assets) or len(assets) > 1:
        raise ValueError("The draft contains unexpected assets")
    asset = assets[0] if assets else upload(token, release, apk)
    if (asset["state"] != "uploaded" or asset["size"] != apk.stat().st_size
            or asset.get("digest") != "sha256:" + digest):
        raise ValueError("GitHub's uploaded APK differs from the verified APK. Release remains a draft.")
    released = request(token, f"/releases/{release['id']}", "PATCH",
                       {"draft": False, "make_latest": "true", "body": body})
    if released["draft"] or released["tag_name"] != tag:
        raise ValueError("GitHub did not confirm publication")
    return released["html_url"]


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("apk", type=Path)
    parser.add_argument("--java", default="java")
    parser.add_argument("--apksigner-jar", required=True)
    parser.add_argument("--aapt2", default="aapt2")
    parser.add_argument("--notes", type=Path)
    parser.add_argument("--publish", action="store_true", help="Publish only after the maintainer approves")
    args = parser.parse_args()
    try:
        gradle = Path(__file__).resolve().parent.parent.joinpath("app/build.gradle").read_text(encoding="utf-8")
        version = re.search(r"^\s*versionName\s+'([\d.]+)'", gradle, re.M).group(1)

        def gradle_int(name):
            return int(re.search(rf"^\s*{name}\s+(\d+)", gradle, re.M).group(1))

        if args.apk.name != f"BD2-Swap-Uncensor-{version}.apk":
            raise ValueError("APK filename must match the release version in app/build.gradle")
        digest = verify(args.apk, version, java=args.java, apksigner=args.apksigner_jar, aapt2=args.aapt2,
                        min_sdk=gradle_int("minSdk"), target_sdk=gradle_int("targetSdk"),
                        version_code=gradle_int("versionCode"))
        print(f"APK SHA-256 {digest}")
        if args.publish:
            if args.notes is None:
                raise ValueError("A release notes file is required with --publish")
            print(publish(args.apk, version, args.notes.read_text(encoding="utf-8"), digest))
        else:
            print("Preflight passed. GitHub was not modified.")
        return 0
    except (AttributeError, OSError, ValueError, subprocess.CalledProcessError) as failure:
        print(f"Release blocked: {failure}", file=sys.stderr)
        return 1


if __name__ == "__main__":
    sys.exit(main())
