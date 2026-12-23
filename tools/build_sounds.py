"""Make the sleigh bells: a 4-second loop of small jingle bells at a trot, worked out from scratch (original audio).

Usage: python3 -I tools/build_sounds.py   (needs ffmpeg)
ffmpeg's own Vorbis encoder only does stereo, so both sides are the same and the mod mixes them back to one, which the game can place in the sky.
"""
import array
import math
import os
import random
import subprocess

OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src", "main", "resources", "assets", "xmas", "sounds", "santa")
RATE, SECONDS = 44100, 4
N = RATE * SECONDS


def main():
    rng = random.Random("xmas:sleigh_bells")
    buf = [0.0] * N

    def ping(at, freq, amp, decay):
        """One small bell: a few partials that don't line up, dying away. Its tail wraps round, so the loop has no seam."""
        for ratio, level in ((1.0, 1.0), (1.51, 0.55), (2.13, 0.3)):
            w, ph, d = 2 * math.pi * freq * ratio / RATE, rng.random() * 6.28, decay / ratio
            start = int(at * RATE)
            for i in range(int(d * 5 * RATE)):
                buf[(start + i) % N] += amp * level * math.sin(w * i + ph) * math.exp(-i / (d * RATE)) * min(1, i / 60)

    bells = [rng.uniform(2300, 4300) for _ in range(9)]
    beat = 0.25
    for k in range(int(SECONDS / beat)):
        strong = 1.0 if k % 2 == 0 else 0.55  # jing-a-ling: a strong shake, then a light one
        for f in bells:
            if rng.random() < 0.8:
                ping(k * beat + rng.uniform(0, 0.035), f * rng.uniform(0.995, 1.005), strong * rng.uniform(0.4, 1), rng.uniform(0.05, 0.11))
            if rng.random() < 0.3:
                ping(k * beat + rng.uniform(0.08, 0.16), f, strong * 0.3, 0.05)
    peak = max(abs(s) for s in buf)
    pcm = array.array("h", (int(s / peak * 0.8 * 32767) for s in buf))
    os.makedirs(OUT, exist_ok=True)
    out = os.path.join(OUT, "sleigh_bells.ogg")
    subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-f", "s16le", "-ar", str(RATE), "-ac", "1", "-i", "-", "-ac", "2", "-map_metadata", "-1",
                    "-fflags", "+bitexact", "-c:a", "vorbis", "-strict", "-2", "-b:a", "128k", out], input=pcm.tobytes(), check=True)
    print("written", os.path.normpath(out), os.path.getsize(out), "bytes")


if __name__ == "__main__":
    main()
