"""Verify an official BD2 release APK before it can be published."""

import argparse
import hashlib
from pathlib import Path
import re
import subprocess
import sys

RELEASE_CERTIFICATE = "a5618e1a70d362a6f98adcab87c587f9fdd0198177d2e8e5ff42a5beba3fce03"
APPLICATION_ID = "local.bd2.costumes"


def run(command):
    result = subprocess.run(command, capture_output=True, text=True, encoding="utf-8", errors="replace")
    if result.returncode:
        raise ValueError((result.stdout + result.stderr).strip() or "Android SDK tool failed")
    return result.stdout


def verify(apk, version, *, java, apksigner, aapt2, min_sdk, target_sdk, version_code=None):
    report = run([java, "-jar", apksigner, "verify", "--verbose", "--print-certs", str(apk)])
    print(report, end="")
    signers = re.findall(r"^Signer #\d+ certificate SHA-256 digest:\s*([\da-f]{64})\s*$",
                         report, flags=re.I | re.M)
    if [signer.lower() for signer in signers] != [RELEASE_CERTIFICATE]:
        raise ValueError("APK must have exactly one signer and match the official release certificate")
    for scheme in ("v2", "v3"):
        if not re.search(rf"^Verified using {scheme} scheme \([^\n]+\): true\s*$", report, flags=re.M):
            raise ValueError(f"APK must verify under Android APK Signature Scheme {scheme}")

    badging = run([aapt2, "dump", "badging", str(apk)])
    expected = {
        "package": APPLICATION_ID,
        "version": version,
        "minSdk": str(min_sdk),
        "targetSdk": str(target_sdk),
    }
    patterns = {
        "package": r"^package: name='([^']+)'",
        "version": r"^package:[^\n]* versionName='([^']+)'",
        "minSdk": r"^sdkVersion:'(\d+)'",
        "targetSdk": r"^targetSdkVersion:'(\d+)'",
    }
    if version_code is not None:
        expected["versionCode"] = str(version_code)
        patterns["versionCode"] = r"^package:[^\n]* versionCode='(\d+)'"
    for field, value in expected.items():
        actual = re.search(patterns[field], badging, flags=re.M)
        if actual is None or actual.group(1) != value:
            raise ValueError(f"APK {field} should be {value}; got {actual.group(1) if actual else 'unknown'}")
    digest = hashlib.sha256()
    with apk.open("rb") as contents:
        for block in iter(lambda: contents.read(1024 * 1024), b""):
            digest.update(block)
    return digest.hexdigest()


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("apk", type=Path)
    parser.add_argument("--version", required=True)
    parser.add_argument("--version-code", type=int)
    parser.add_argument("--java", default="java")
    parser.add_argument("--apksigner-jar", required=True)
    parser.add_argument("--aapt2", default="aapt2")
    parser.add_argument("--min-sdk", type=int, default=26)
    parser.add_argument("--target-sdk", type=int, default=34)
    args = parser.parse_args()
    try:
        digest = verify(args.apk, args.version, java=args.java, apksigner=args.apksigner_jar,
                        aapt2=args.aapt2, min_sdk=args.min_sdk, target_sdk=args.target_sdk,
                        version_code=args.version_code)
    except (OSError, ValueError) as failure:
        print(f"Release blocked: {failure}", file=sys.stderr)
        return 1
    print(f"APK SHA-256 {digest}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
