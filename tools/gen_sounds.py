#!/usr/bin/env python3
"""Erzeugt die Sounds des Bohrroboters selbst (kein fremdes Material, keine Lizenzfragen).

Aufruf aus dem Repo-Wurzelordner:  python3 tools/gen_sounds.py
Benoetigt numpy und ffmpeg (mit libvorbis). Alle Sounds sind mono (Voraussetzung fuer Positionsklang),
44,1 kHz, leise und tief gehalten, damit sie auch nach Minuten nicht nerven. Die Zufallszahlen sind fest,
das Ergebnis ist bei jedem Aufruf gleich.
"""
import subprocess
import tempfile
import wave
from pathlib import Path

import numpy as np

SR = 44100
OUT = Path(__file__).resolve().parent.parent / "src/main/resources/assets/bohrroboter/sounds/entity/drill_robot"
rng = np.random.default_rng(7)


def t_axis(sec):
    return np.arange(int(SR * sec)) / SR


def lowpass(x, cutoff):
    """Brickwall-Tiefpass ueber FFT (ausreichend fuer Geraeusche)."""
    spec = np.fft.rfft(x)
    freqs = np.fft.rfftfreq(len(x), 1 / SR)
    spec[freqs > cutoff] = 0
    return np.fft.irfft(spec, len(x))


def highpass(x, cutoff):
    spec = np.fft.rfft(x)
    freqs = np.fft.rfftfreq(len(x), 1 / SR)
    spec[freqs < cutoff] = 0
    return np.fft.irfft(spec, len(x))


def fade(x, fin, fout):
    n_in, n_out = int(SR * fin), int(SR * fout)
    env = np.ones(len(x))
    if n_in:
        env[:n_in] = np.linspace(0, 1, n_in) ** 2
    if n_out:
        env[-n_out:] = np.linspace(1, 0, n_out) ** 2
    return x * env


def normalize(x, peak):
    return x / max(1e-9, np.max(np.abs(x))) * peak


def clank(freqs, length, decay):
    """Gedaempfter Metallklang aus mehreren Teiltoenen (inharmonisch)."""
    t = t_axis(length)
    out = np.zeros(len(t))
    for i, f in enumerate(freqs):
        out += np.sin(2 * np.pi * f * t + rng.uniform(0, 6.28)) * np.exp(-t * decay * (1 + 0.4 * i)) / (1 + i)
    out[:60] *= np.linspace(0, 1, 60)  # weicher Einsatz, kein Knacken
    return out


def bandpass(x, lo, hi):
    return highpass(lowpass(x, hi), lo)


def drill():
    """Bohrschnecke: kurzer, nahtlos wiederholbarer Abschnitt (0,7 s, 10 Schlaege), deutlich praesenter als vorher."""
    sec = 0.7
    t = t_axis(sec)
    beat = 10  # Schlaege pro Sekunde, ganzzahlig im Abschnitt -> kein Sprung bei der Wiederholung
    rumble = lowpass(rng.standard_normal(len(t)), 300)
    motor = sum(np.sin(2 * np.pi * 50 * k * t) / k for k in (1, 2, 3, 4)) * 0.5
    pulse = 0.6 + 0.4 * np.sin(2 * np.pi * beat * t) ** 2
    # Schneckenwendel: mittleres Knirschen im Takt der Schlaege, dazu ein heller Gesteinsanteil
    grind = bandpass(rng.standard_normal(len(t)), 400, 2600) * (np.sin(2 * np.pi * beat * t) ** 2) * 0.9
    bite = bandpass(rng.standard_normal(len(t)), 1500, 5000) * (np.sin(2 * np.pi * beat * t + 0.8) ** 8) * 0.35
    x = (rumble * 1.3 + motor) * pulse + grind + bite
    # Kein Ein-/Ausblenden: Der Clip ist als Endlosschleife gedacht (alle Anteile sind periodisch in 0,7 s)
    return normalize(x, 0.97)


def drive():
    """Fahrgeraeusch: tiefer Motor mit leichtem Kettenrasseln, 0,8 s nahtlos wiederholbar (alle Anteile periodisch)."""
    sec = 0.8
    t = t_axis(sec)
    # Motor: Grundton 40 Hz (32 volle Perioden im Abschnitt) mit Obertoenen, leichte Drehzahlschwankung 2,5 Hz
    wob = 1 + 0.15 * np.sin(2 * np.pi * 2.5 * t)
    motor = sum(np.sin(2 * np.pi * 40 * k * t) / k for k in (1, 2, 3, 4, 5)) * wob
    motor = lowpass(motor, 400)
    # Auspuffschlaege 20 pro Sekunde
    puff = (np.sin(2 * np.pi * 20 * t) ** 4) * lowpass(rng.standard_normal(len(t)), 220) * 1.4
    rattle = bandpass(rng.standard_normal(len(t)), 500, 2200) * (np.sin(2 * np.pi * 5 * t) ** 6) * 0.25
    x = motor * 0.9 + puff + rattle
    return normalize(x, 0.8)


def start():
    sec = 1.0
    t = t_axis(sec)
    f = 28 + 62 * (1 - np.exp(-t * 3.5))  # Motor dreht hoch
    phase = np.cumsum(f) / SR
    motor = sum(np.sin(2 * np.pi * phase * k) / k for k in (1, 2, 3, 4)) * 0.5
    motor = lowpass(motor, 600)
    thud = clank([70, 140, 310], 0.25, 18)
    x = motor * np.linspace(0.2, 1, len(t)) ** 0.7
    x[: len(thud)] += thud * 1.2
    x += lowpass(rng.standard_normal(len(t)), 300) * 0.25 * np.linspace(0.2, 1, len(t))
    x = fade(x, 0.01, 0.25)
    return normalize(x, 0.5)


def stop():
    sec = 0.9
    t = t_axis(sec)
    f = 90 * np.exp(-t * 2.2) + 22
    phase = np.cumsum(f) / SR
    motor = lowpass(sum(np.sin(2 * np.pi * phase * k) / k for k in (1, 2, 3)) * 0.5, 500) * np.exp(-t * 2.0)
    thud_at = int(SR * 0.55)
    thud = clank([60, 120, 260, 540], 0.3, 20)
    x = motor
    x[thud_at:thud_at + len(thud)] += thud[: len(x) - thud_at] * 0.9
    x += lowpass(rng.standard_normal(len(t)), 250) * 0.2 * np.exp(-t * 3)
    x = fade(x, 0.01, 0.15)
    return normalize(x, 0.5)


def write_ogg(name, samples):
    OUT.mkdir(parents=True, exist_ok=True)
    pcm = (np.clip(samples, -1, 1) * 32767).astype("<i2")
    with tempfile.TemporaryDirectory() as tmp:
        wav = Path(tmp) / f"{name}.wav"
        with wave.open(str(wav), "wb") as w:
            w.setnchannels(1)
            w.setsampwidth(2)
            w.setframerate(SR)
            w.writeframes(pcm.tobytes())
        subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-i", str(wav), "-c:a", "libvorbis", "-q:a", "4",
                        str(OUT / f"{name}.ogg")], check=True)


if __name__ == "__main__":
    for name, fn in (("drill", drill), ("start", start), ("stop", stop), ("drive", drive)):
        write_ogg(name, fn())
    print("Sounds geschrieben nach", OUT)
