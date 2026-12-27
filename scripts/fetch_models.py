"""Fetch the official MediaPipe models with fixed SHA-256 verification."""
import hashlib
import os
import pathlib
import tempfile
import urllib.request

MODELS = {
    "pose_landmarker_full.task": (
        "https://storage.googleapis.com/mediapipe-models/pose_landmarker/pose_landmarker_full/float16/1/pose_landmarker_full.task",
        "5134a3aad27a58b93da0088d431f366da362b44e3ccfbe3462b3827a839011b1",
    ),
    "pose_landmarker_lite.task": (
        "https://storage.googleapis.com/mediapipe-models/pose_landmarker/pose_landmarker_lite/float16/1/pose_landmarker_lite.task",
        "59929e1d1ee95287735ddd833b19cf4ac46d29bc7afddbbf6753c459690d574a",
    ),
}
DEST = pathlib.Path(__file__).resolve().parents[1] / "app/src/main/assets"
DEST.mkdir(parents=True, exist_ok=True)
for name, (url, expected) in MODELS.items():
    target = DEST / name
    if target.is_file() and hashlib.sha256(target.read_bytes()).hexdigest() == expected:
        print(f"{name}: verified")
        continue
    fd, temp = tempfile.mkstemp(dir=DEST, prefix=name + ".")
    try:
        h = hashlib.sha256()
        size = 0
        with os.fdopen(fd, "wb") as out, urllib.request.urlopen(url, timeout=90) as response:
            while chunk := response.read(65536):
                size += len(chunk)
                if size > 20_000_000:
                    raise ValueError("Unexpected model size")
                out.write(chunk)
                h.update(chunk)
        if h.hexdigest() != expected:
            raise ValueError(f"Model checksum mismatch: {name}")
        os.replace(temp, target)
        print(f"{name}: downloaded and verified")
    finally:
        if os.path.exists(temp):
            os.unlink(temp)
