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


def entry(name, artifact, container, dictionary=False):
    review = json.loads(template.read_bytes())
    if forms:
        review["scope"]["allowedFields"] = ["form"]
        review["scope"]["operationFields"] = {}
        if compare:
            review["scope"].update(retainRecordOrder=True, retainRecordIdentifiers=True,
                                   retainSourcePositions=True)
        for op in review["permissions"]:
            review["permissions"][op] = (
                op in ("process", "transform") or compare and op in ("compare", "retain", "trace")
            )
    source = review["source"]
    source.update(distribution=name, artifactSha256=digest(root / artifact))
    identity = {k: source[k] for k in ("id", "release", "distribution", "layer", "artifactSha256")}
    profile = {
        "schemaVersion": 1, "id": name, "version": "1",
        "resource": {"id": source["id"], "release": source["release"],
                     "rightsRef": review["rights"]["reviewReference"]},
        "container": container, "input": {"format": "hunspell-dic" if dictionary else "text"},
        "fields": [{"target": target, **({"path": ["word"]} if dictionary else {"line": True})}]
    }
    return {
        "id": name, "artifact": artifact, "source": identity,
        "manifest": write(name + "-review.json", review),
        "profile": write(name + "-profile.json", profile),
        "language": "bg", "fields": [target], "encoding": "UTF-8"
    }


compare = sys.argv[2:] == ["--compare"]
forms = compare or sys.argv[2:] == ["--forms"]
target = "form" if forms else "lemma"
root = Path(sys.argv[1])
root.mkdir()
template = Path(__file__).parent / "src/main/resources/source/restricted.json"
text = "кни́га\nвода́\nвъ́лна\nград\nпланина́\nпланина́\n" if forms else "книга\n"
dic = "5\nкнига/A\nвода́\nвълна́\nград\nрека́\n" if forms else "дума\n"
(root / "words.txt").write_bytes(text.encode())
if forms:
    (root / "bg.dic").write_bytes(dic.encode())
    with zipfile.ZipFile(root / "A.zip", "x") as archive:
        archive.writestr(zipfile.ZipInfo("words.txt"), text.encode())
archive_name = "B.zip" if forms else "words.zip"
with zipfile.ZipFile(root / archive_name, "x") as archive:
    for name in ("skip", "bg.dic"):
        item = zipfile.ZipInfo(name)
        item.create_system = 3
        archive.writestr(item, dic.encode() if name == "bg.dic" else "дума\n".encode())

if compare:
    for side, member in (("A", "words.txt"), ("B", "bg.dic")):
        container = {"outer": "ZIP", "members": [member]}
        write(side + ".json", {
            "schemaVersion": 1, "id": side, "revision": "1", "toolRevision": "example-1",
            "inputs": [entry(side, side + ".zip", container, side == "B")]
        })
else:
    write("collection.json", {
        "schemaVersion": 1, "id": "forms" if forms else "demo", "revision": "1",
        "toolRevision": "example-1",
        "inputs": [entry("plain", "words.txt", {"outer": "PLAIN"}),
                   entry("archive", archive_name, {"outer": "ZIP", "members": ["bg.dic"]}, forms)]
    })
