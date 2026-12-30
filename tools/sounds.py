"""Makes the rest timer's and the tick's sounds. Needs ffmpeg: python tools/sounds.py"""
import math, os, struct, subprocess, tempfile, wave

RATE = 44100
OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '../app/src/main/res/raw')


def bell(t, base, fade):
    """A struck bell: partials that aren't multiples of each other, the high ones dying first."""
    return sum(level * math.exp(-t * fade * k) * math.sin(2 * math.pi * base * ratio * t)
               for ratio, level, k in ((1, 1, 1), (2.76, .45, 1.9), (5.4, .2, 3.4)))


def cloc(t):
    """A wooden knock: a low tone that drops in pitch and is gone in a tenth of a second."""
    if not 0 <= t < .2: return 0
    phase = 2 * math.pi * (620 * t + 260 * (1 - math.exp(-t * 60)) / 60)
    return math.exp(-t * 38) * (math.sin(phase) + .5 * math.exp(-t * 60) * math.sin(phase * 2.6))


def save(name, seconds, level, wave_at):
    raw = [wave_at(i / RATE) * min(1, i / RATE / .002) * min(1, (seconds - i / RATE) / .03) for i in range(int(seconds * RATE))]
    peak = max(map(abs, raw))
    with tempfile.TemporaryDirectory() as folder:
        path = os.path.join(folder, 'a.wav')
        with wave.open(path, 'wb') as f:
            f.setnchannels(1); f.setsampwidth(2); f.setframerate(RATE)
            f.writeframes(b''.join(struct.pack('<h', int(v / peak * level * 32767)) for v in raw))
        subprocess.run(['ffmpeg', '-v', 'error', '-y', '-i', path, '-c:a', 'libvorbis', '-q:a', '5', os.path.join(OUT, name + '.ogg')], check=True)


# In one file, so that the three knocks are exactly a second apart, as the vibration is.
save('countdown', 2.3, .9, lambda t: cloc(t) + cloc(t - 1) + cloc(t - 2))
save('rest_over', 1.6, .9, lambda t: bell(t, 1319, 3.2))
save('tick', .5, .5, lambda t: bell(t, 2093, 9))
