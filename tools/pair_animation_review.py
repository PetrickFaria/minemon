"""Synchronize recordings of the same in-game sequence without adding frames."""

import argparse
import json
from pathlib import Path
import subprocess


def capture(base, dex):
    manifest, = base.glob(f"*-{dex}/video/*.json")
    data = json.loads(manifest.read_text())
    return data, manifest.with_suffix(".mp4")


def encode(before, after, destination, name, edition="2.29"):
    source_a, video_a = before
    source_b, video_b = after
    scenes_a, scenes_b = source_a["scenes"], source_b["scenes"]
    assert len(scenes_a) == len(scenes_b)
    filters = []
    for i, (a, b) in enumerate(zip(scenes_a, scenes_b, strict=True)):
        assert a["state"] == b["state"] and a["medium"] == b["medium"]
        length = min(a["frame_count"], b["frame_count"])
        for index, scene in enumerate((a, b)):
            label = "ANTES" if index == 0 else f"DEPOIS · {edition}"
            start = round(scene["start"] * 60)
            filters.append(
                f"[{index}:v]trim=start_frame={start}:end_frame={start + length},"
                f"setpts=PTS-STARTPTS,scale=960:540:flags=lanczos,pad=960:1080:0:270:0x131820,"
                f"drawtext=fontfile=/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf:"
                f"text='{label}':x=(w-tw)/2:y=210:fontsize=30:fontcolor=white[v{i}_{index}];"
            )
        filters.append(
            f"[v{i}_0][v{i}_1]hstack,"
            f"drawtext=fontfile=/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf:"
            f"text='{name}':x=(w-tw)/2:y=87:fontsize=45:fontcolor=white[s{i}];"
        )
    filters.append("".join(f"[s{i}]" for i in range(len(scenes_a))) + f"concat=n={len(scenes_a)}:v=1:a=0,settb=1/60,setpts=N[out]")
    subprocess.run(
        ["ffmpeg", "-v", "error", "-nostdin", "-y", "-i", str(video_a), "-i", str(video_b), "-filter_complex_threads", "2",
         "-filter_complex", "".join(filters), "-map", "[out]", "-an", "-c:v", "libx264", "-threads", "3",
         "-r", "60", "-enc_time_base", "1:60", "-fps_mode", "cfr", "-crf", "18", "-preset", "veryfast", "-pix_fmt", "yuv420p", "-movflags", "+faststart", str(destination)],
        check=True,
    )
    probe = subprocess.check_output(
        ["ffprobe", "-v", "error", "-select_streams", "v:0", "-show_entries",
         "stream=width,height,avg_frame_rate,codec_name,nb_frames", "-of", "json", str(destination)], text=True
    )
    stream, = json.loads(probe)["streams"]
    assert (stream["width"], stream["height"], stream["avg_frame_rate"], stream["codec_name"]) == (1920, 1080, "60/1", "h264"), stream
    assert int(stream["nb_frames"]) == sum(min(a["frame_count"], b["frame_count"]) for a, b in zip(scenes_a, scenes_b, strict=True)), stream
    subprocess.run(["ffmpeg", "-v", "error", "-xerror", "-nostdin", "-i", str(destination), "-f", "null", "-"], check=True)
    destination.with_suffix(".json").write_text(json.dumps({"stream": stream, "before": source_a, "after": source_b}, ensure_ascii=False, indent=2) + "\n")


def main():
    args = argparse.ArgumentParser(description=__doc__)
    for name in ("before", "after", "output"):
        args.add_argument(name, type=Path)
    args.add_argument("--dex", nargs="+", type=int, default=[144, 146, 207, 251, 269, 278, 329])
    args.add_argument("--edition", default="2.29")
    paths = args.parse_args()
    for dex in paths.dex:
        before = capture(paths.before, dex)
        after = capture(paths.after, dex)
        first = after[0]["scenes"][0]
        output = paths.output / first["region"]
        output.mkdir(parents=True, exist_ok=True)
        encode(before, after, output / f"{dex:03d}-{first['slug']}-comparativo.mp4", f"#{dex:03d}  {first['name']}", paths.edition)


if __name__ == "__main__":
    main()
