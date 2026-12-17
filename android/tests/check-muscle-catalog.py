"""Validate the bundled browser assets without an emulator or network access."""
import argparse
import json
from pathlib import Path

parser = argparse.ArgumentParser()
parser.add_argument("--upstream-catalog", type=Path)
args = parser.parse_args()
assets = Path(__file__).resolve().parents[1] / "app" / "assets"
catalog = json.loads((assets / "muscle_catalog.json").read_text())
expected = {
    "chest": {"chest"}, "back": {"lats", "middle back"}, "shoulders": {"shoulders"},
    "biceps": {"biceps"}, "triceps": {"triceps"}, "forearms": {"forearms"},
    "core": {"abdominals"}, "quads": {"quadriceps"}, "hamstrings": {"hamstrings"},
    "glutes": {"glutes"}, "calves": {"calves"},
}
if args.upstream_catalog:
    upstream = {e["id"]: e for e in json.loads(args.upstream_catalog.read_text())}
else:
    upstream = None
assert set(g["id"] for g in catalog["groups"]) == set(expected)
assert len(catalog["groups"]) == len(expected)
assert (assets / "free-exercise-db-license.txt").is_file()
ids = set()
for group in catalog["groups"]:
    assert group["name"] and group["description"]
    assert len(group["exercises"]) >= 2
    for exercise in group["exercises"]:
        id = exercise["id"]
        assert id not in ids, id
        ids.add(id)
        assert exercise["cue"] and exercise["equipment"] and exercise["name"], id
        assert exercise["images"] in [[f"{folder}/{id}-{n}.jpg" for n in (0, 1)] for folder in ("guides", "muscle-guides")]
        for image in exercise["images"]:
            photo = (assets / image).read_bytes()
            assert photo.startswith(bytes.fromhex("ffd8")) and photo.endswith(bytes.fromhex("ffd9")), image
        if upstream is not None:
            item = upstream[id]
            assert set(item["primaryMuscles"]) & expected[group["id"]], id
            assert item["images"] == [f"{id}/{n}.jpg" for n in (0, 1)]
print(f"Validated {len(catalog['groups'])} muscle groups and {len(ids)} exercises with local pose pairs.")
