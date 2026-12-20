"""Validate an incremental resource release offline, or publish its assets after confirmation."""
import argparse
import hashlib
import json
from pathlib import Path
from publish_release import credentials, git, request, upload
from resource_pack import MANIFEST, verified


def validate(folder):
    old = verified(MANIFEST)
    new = verified(folder / "manifest.json")
    revision = new["revision"]
    if revision <= old["revision"] or new["minCode"] < old["minCode"]:
        raise ValueError("Outdated resource revision")
    known = {(f["sha"], f["size"], f["source"]) for f in old["files"]}
    originals = {(f["name"], f["sha"]) for f in old["files"] if f["source"] == 0}
    uploads = {}
    for row in new["files"]:
        digest = row["sha"]
        if row["source"] == revision:
            path = folder / (digest + ".bin")
            if path.stat().st_size != row["size"] or hashlib.sha256(path.read_bytes()).hexdigest() != digest:
                raise ValueError("Local resource does not match signed manifest")
            uploads[path.name] = (path, digest)
        elif (digest, row["size"], row["source"]) not in known or (
                row["source"] == 0 and (row["name"], digest) not in originals):
            raise ValueError("Resource refers to an unknown previous asset")
    return new, uploads


def publish(doc, uploads):
    tag = "resources-" + str(doc["revision"])
    head = git("rev-parse", "HEAD").strip()
    token = credentials()
    if request(token, "/git/ref/heads/main")["object"]["sha"] != head:
        raise ValueError("Check out the current main branch before publishing resources")
    remote = request(token, "/contents/resources/manifest.json?ref=main")
    import base64
    if json.loads(base64.b64decode(remote["content"])) != json.loads(MANIFEST.read_bytes()):
        raise ValueError("The current GitHub manifest differs from the local one")
    release = next((r for r in request(token, "/releases?per_page=100") if r["tag_name"] == tag), None)
    if release is None:
        release = request(token, "/releases", "POST", {
            "tag_name": tag, "target_commitish": head, "name": "Resource update R" + str(doc["revision"]),
            "body": doc["notes"] + "\n\n" + doc["english"], "draft": True, "prerelease": False,
        })
    if not release["draft"] or release["target_commitish"] != head:
        raise ValueError("Release already published or draft points at another commit")
    existing = {a["name"]: a for a in release["assets"]}
    if not existing.keys() <= uploads.keys():
        raise ValueError("Unexpected files in the release draft")
    for name, (path, sha) in uploads.items():
        asset = existing.get(name) or upload(token, release, path, "application/octet-stream")
        if (asset["state"] != "uploaded" or asset["size"] != path.stat().st_size
                or asset.get("digest") != "sha256:" + sha):
            raise ValueError("Upload verification failed. Release remains a draft.")
    result = request(token, f"/releases/{release['id']}", "PATCH", {"draft": False, "make_latest": "false"})
    if result["draft"] or result["tag_name"] != tag:
        raise ValueError("Resource publication not confirmed")
    print(result["html_url"])
    print("Assets published. Verify downloads before updating resources/manifest.json on main.")


if __name__ == "__main__":
    cli = argparse.ArgumentParser(description=__doc__)
    cli.add_argument("folder", type=Path)
    cli.add_argument("--publish", metavar="resources-N", help="Requires explicit approval for this revision")
    args = cli.parse_args()
    document, files = validate(args.folder)
    tag = f"resources-{document['revision']}"
    print(tag, len(files), "changed files")
    print(document["notes"], document["english"], sep="\n")
    if args.publish:
        if args.publish != tag:
            cli.error("Publication tag must match the signed revision")
        publish(document, files)
    else:
        print("Offline validation only. Nothing uploaded.")
