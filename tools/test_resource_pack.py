"""Offline test using a temporary key, a stub GitHub release and synthetic deltas."""
from pathlib import Path
from types import SimpleNamespace
from tempfile import TemporaryDirectory
from unittest.mock import patch
import base64
import hashlib
import json
import unittest

from cryptography.hazmat.primitives.asymmetric import ec
import publish_resources as publish
import resource_pack as pack


class ReleaseTest(unittest.TestCase):
    def test_resource_release(self):
        with TemporaryDirectory() as tmp:
            folder = Path(tmp)
            (folder / "variants").mkdir()
            for name in ("labels-en.json", "groups.json"):
                (folder / name).write_text("{}", encoding="utf-8")
            (folder / "variants.json").write_text('[{"apply":"a.gz","restore":"b.gz","previous":{}}]', encoding="utf8")
            patchfile = folder / "variants/a.gz"
            patchfile.write_bytes(b"test1")
            (folder / "variants/b.gz").write_bytes(b"test2")
            key = ec.generate_private_key(ec.SECP256R1())
            (folder / "test.der").write_bytes(pack.public_bytes(key))
            baseline = folder / "resources/manifest.json"
            args = SimpleNamespace(command="init", local=folder, base=folder, min_code=33, notes="", english="",
                                   revision=1, out=folder / "out", previous=baseline)
            with patch.object(pack, "signing_key", return_value=key), patch.object(pack, "PUBLIC", folder / "test.der"), \
                    patch.object(pack, "MANIFEST", baseline), patch.object(publish, "MANIFEST", baseline):
                pack.build(args)
                patchfile.write_bytes(b"replacement")
                args.command = "prepare"
                pack.build(args)
                doc, uploads = publish.validate(args.out)
                self.assertEqual(len(uploads), 1)
                asset, expected = next(iter(uploads.values()))
                self.assertEqual(expected, hashlib.sha256(b"replacement").hexdigest())
                final = []

                def fake_request(token, route, method="GET", body=None):
                    if route == "/git/ref/heads/main":
                        return {"object": {"sha": "test"}}
                    if route.startswith("/contents/"):
                        return {"content": base64.b64encode(baseline.read_bytes())}
                    if route.startswith("/releases?"):
                        return []
                    if method == "POST":
                        self.assertTrue(body["draft"])
                        return {**body, "id": 1, "assets": []}
                    self.assertEqual(method, "PATCH")
                    self.assertEqual(body["make_latest"], "false")
                    final.append(body)
                    return {"tag_name": "resources-1", "draft": False, "html_url": "mock"}

                uploaded = dict(state="uploaded", size=asset.stat().st_size, digest="sha256:" + expected)
                with patch.object(publish, "credentials", return_value="mock"), patch.object(publish, "git", return_value="test"), \
                        patch.object(publish, "request", side_effect=fake_request), patch.object(publish, "upload", return_value=uploaded):
                    publish.publish(doc, uploads)
                    self.assertEqual(len(final), 1)
                    uploaded["digest"] = "bad"
                    with self.assertRaises(ValueError):
                        publish.publish(doc, uploads)
                    self.assertEqual(len(final), 1)
                asset.write_bytes(b"corrupt")
                with self.assertRaises(ValueError):
                    publish.validate(args.out)


if __name__ == "__main__":
    unittest.main()
