"""Generate an offline collection in a fresh directory with Python 3."""
import hashlib
import json
from pathlib import Path
import sys
import zipfile


def digest(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()


def write(name, value):
    path = root / name
    path.write_bytes((json.dumps(value, separators=(",", ":")) + "\n").encode())
    return {"path": name, "sha256": digest(path)}


def entry(name, artifact, container):
    review = json.loads(template.read_bytes())
    source = review["source"]
    source.update(distribution=name, artifactSha256=digest(root / artifact))
    identity = {k: source[k] for k in ("id", "release", "distribution", "layer", "artifactSha256")}
    profile = {
        "schemaVersion": 1, "id": name, "version": "1",
        "resource": {"id": source["id"], "release": source["release"],
                     "rightsRef": review["rights"]["reviewReference"]},
        "container": container, "input": {"format": "text"},
        "fields": [{"target": "lemma", "line": True}]
    }
    return {
        "id": name, "artifact": artifact, "source": identity,
        "manifest": write(name + "-review.json", review),
        "profile": write(name + "-profile.json", profile),
        "language": "bg", "fields": ["lemma"], "encoding": "UTF-8"
    }


root = Path(sys.argv[1])
root.mkdir()
template = Path(__file__).parent / "src/main/resources/source/restricted.json"
(root / "words.txt").write_bytes("книга\n".encode())
with zipfile.ZipFile(root / "words.zip", "x") as archive:
    for name in ("skip", "bg.dic"):
        item = zipfile.ZipInfo(name)
        item.create_system = 3
        archive.writestr(item, "дума\n".encode())

write("collection.json", {
    "schemaVersion": 1, "id": "demo", "revision": "1", "toolRevision": "example-1",
    "inputs": [entry("plain", "words.txt", {"outer": "PLAIN"}),
               entry("archive", "words.zip", {"outer": "ZIP", "members": ["bg.dic"]})]
})
