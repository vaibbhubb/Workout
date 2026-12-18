"""Verify unique groups, the source/pose mapping and optional full photo decodes."""
import argparse
import hashlib
import json
from pathlib import Path

parser = argparse.ArgumentParser()
parser.add_argument("--upstream-catalog", type=Path)
parser.add_argument("--upstream-photos", type=Path, help="Directory of pinned original <id>-<position>.jpg photos")
parser.add_argument("--decode-images", action="store_true")
args = parser.parse_args()
assets = Path(__file__).resolve().parents[1] / "app" / "assets"
catalog = json.loads((assets / "muscle_catalog.json").read_text(encoding="utf-8"))
expected = {
    "chest": {"chest"}, "back": {"lats", "middle back", "lower back"}, "shoulders": {"shoulders"},
    "biceps": {"biceps"}, "triceps": {"triceps"}, "forearms": {"forearms"},
    "core": {"abdominals"}, "quads": {"quadriceps"}, "hamstrings": {"hamstrings"},
    "glutes": {"glutes"}, "calves": {"calves"},
}
subgroups = {
    "back": {"lats", "mid_upper_back", "lower_back"},
    "shoulders": {"front_delts", "lateral_delts", "rear_delts"},
}
back_primary = {"lats": "lats", "mid_upper_back": "middle back", "lower_back": "lower back"}
original = {"Hanging_Leg_Raise": "core", "EZ_Bar_Reverse_Curl": "forearms"}
upstream = ({e["id"]: e for e in json.loads(args.upstream_catalog.read_text())}
            if args.upstream_catalog else None)

assert catalog["sourceCommit"] == "1970b4a8326c2e2f65d289aca7f9b7420fddf48e"
assert set(g["id"] for g in catalog["groups"]) == set(expected)
assert len(catalog["groups"]) == len(expected)
assert (assets / "free-exercise-db-license.txt").is_file()
if args.decode_images or args.upstream_photos:
    from PIL import Image, ImageChops, ImageStat
ids, paths = set(), set()
rescaled, decoded, source_checks = 0, 0, 0
for group in catalog["groups"]:
    gid = group["id"]
    exercises = group["exercises"]
    sections = {s["id"] for s in group.get("subgroups", [])}
    assert sections == subgroups.get(gid, set()), gid
    assert group["name"] and group["description"]
    assert len(exercises) >= 11, gid
    assert len({e["name"].casefold() for e in exercises}) == len(exercises), gid
    assert {e["subgroup"] for e in exercises if "subgroup" in e} == sections, gid
    if gid == "back":
        assert group["crossLinks"] == [{"label": "Rear delts (shoulders)", "group": "shoulders", "subgroup": "rear_delts"}]
    else:
        assert "crossLinks" not in group
    for ex in exercises:
        eid = ex["id"]
        assert eid not in ids, eid
        ids.add(eid)
        assert all(ex[k] for k in ("cue", "equipment", "name", "movement")), eid
        assert ex["images"] in [[f"{folder}/{eid}-{n}.jpg" for n in (0, 1)] for folder in ("guides", "muscle-guides")]
        if eid in original:
            assert ex["source"] == "workout-original" and original[eid] == gid
        elif upstream is not None:
            source_id = ex.get("sourceId", eid)
            assert source_id == eid or (eid, source_id) == ("Hanging_Knee_Raise", "Hanging_Leg_Raise")
            item = upstream[source_id]
            primary = set(item["primaryMuscles"])
            assert primary & expected[gid], (eid, primary)
            if gid == "back":
                assert back_primary[ex["subgroup"]] in primary, (eid, primary)
            assert item["images"] == [f"{source_id}/{n}.jpg" for n in (0, 1)], eid
            source_checks += 1
        for image in ex["images"]:
            photo = assets / image
            assert image not in paths, image
            paths.add(image)
            data = photo.read_bytes()
            assert data.startswith(bytes.fromhex("ffd8")) and data.endswith(bytes.fromhex("ffd9")), image
            if args.decode_images or args.upstream_photos:
                with Image.open(photo) as im:
                    im.load()
                    assert im.format == "JPEG" and min(im.size) >= 120, image
                    decoded += 1
                    src_name = photo.name.replace(eid, ex.get("sourceId", eid), 1)
                    orig = args.upstream_photos / src_name if args.upstream_photos and eid not in original else None
                    if orig and orig.exists():
                        # A resized copy must show the exact same pixels/composition, modulo JPEG loss.
                        with Image.open(orig) as upstream_im:
                            original_pose = upstream_im.convert("RGB")
                            original_pose.thumbnail((420,420))
                            assert im.size == original_pose.size, image
                            d = ImageChops.difference(im.convert("RGB"), original_pose)
                            assert max(ImageStat.Stat(d).mean) < 10, image
                        rescaled += 1
        assert hashlib.sha256((assets / ex["images"][0]).read_bytes()).digest() != hashlib.sha256((assets / ex["images"][1]).read_bytes()).digest(), eid
assert original.keys() <= ids
print(f"Validated {len(catalog['groups'])} groups, {len(ids)} unique exercises, {len(paths)} pose assets; {decoded} decoded, {source_checks} upstream primary matches, {rescaled} composition comparisons.")
