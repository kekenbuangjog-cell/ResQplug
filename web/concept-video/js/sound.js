// ============================================================
// Web Audio 8-bit Chiptune Sound System for ResQPlug
// ============================================================
class SoundManager {
    constructor() {
        this.ctx           = null;
        this.masterGain    = null;
        this.masterVolume  = 0.85;
        this.isMuted       = false;
        this.initialized   = false;
        this.rainSource    = null;
        this.rainGain      = null;
        this.windSource    = null;
        this.windGain      = null;
        this.currentMusic  = null;
        this.musicInterval = null;
    }

    init() {
        if (this.initialized) return;
        try {
            this.ctx = new (window.AudioContext || window.webkitAudioContext)();
            this.masterGain = this.ctx.createGain();
            this.masterGain.gain.value = this.isMuted ? 0 : this.masterVolume;
            this.masterGain.connect(this.ctx.destination);
            this.initialized = true;
        } catch (e) {
            console.warn('Web Audio not supported:', e);
        }
    }

    setMasterVolume(vol) {
        this.masterVolume = Math.max(0, Math.min(1, vol));
        if (this.masterGain && this.ctx && !this.isMuted) {
            this.masterGain.gain.setTargetAtTime(this.masterVolume, this.ctx.currentTime, 0.05);
        }
    }

    mute() {
        this.isMuted = true;
        if (this.masterGain && this.ctx) {
            this.masterGain.gain.setTargetAtTime(0, this.ctx.currentTime, 0.05);
        }
    }

    unmute() {
        this.isMuted = false;
        if (this.masterGain && this.ctx) {
            this.masterGain.gain.setTargetAtTime(this.masterVolume, this.ctx.currentTime, 0.05);
        }
    }

    toggleMute() {
        if (this.isMuted) {
            this.unmute();
        } else {
            this.mute();
        }
        return this.isMuted;
    }

    // ============================================================
    // CORE: 8-bit tone with proper ADSR envelope
    // ============================================================
    playTone(freq, duration, type, volume, options) {
        if (!this.ctx || !this.masterGain) return;
        options = options || {};
        type    = type   || 'square';
        volume  = volume || 0.25;

        var attack  = options.attack  || 0.005;
        var decay   = options.decay   || 0.05;
        var sustain = options.sustain || 0.7;
        var release = options.release || 0.08;

        var osc  = this.ctx.createOscillator();
        var gain = this.ctx.createGain();
        var now  = this.ctx.currentTime;

        osc.type = type;
        osc.frequency.setValueAtTime(freq, now);

        // Pitch sweep for 8-bit feel (optional)
        if (options.sweep) {
            osc.frequency.linearRampToValueAtTime(freq * options.sweep, now + duration * 0.5);
        }

        // ADSR
        gain.gain.setValueAtTime(0, now);
        gain.gain.linearRampToValueAtTime(volume, now + attack);
        gain.gain.linearRampToValueAtTime(volume * sustain, now + attack + decay);
        gain.gain.setValueAtTime(volume * sustain, now + duration - release);
        gain.gain.linearRampToValueAtTime(0, now + duration);

        osc.connect(gain);
        gain.connect(this.masterGain);
        osc.start(now);
        osc.stop(now + duration + 0.01);
    }

    // 8-bit noise burst (white noise → simulates percussion/static)
    playNoise(duration, volume, filterFreq) {
        if (!this.ctx) return;
        var bufSize = Math.floor(this.ctx.sampleRate * duration);
        var buf     = this.ctx.createBuffer(1, bufSize, this.ctx.sampleRate);
        var data    = buf.getChannelData(0);
        for (var i = 0; i < bufSize; i++) data[i] = Math.random() * 2 - 1;

        var source = this.ctx.createBufferSource();
        source.buffer = buf;

        var filter = this.ctx.createBiquadFilter();
        filter.type = 'highpass';
        filter.frequency.value = filterFreq || 800;

        var gain = this.ctx.createGain();
        gain.gain.setValueAtTime(volume || 0.15, this.ctx.currentTime);
        gain.gain.exponentialRampToValueAtTime(0.001, this.ctx.currentTime + duration);

        source.connect(filter);
        filter.connect(gain);
        gain.connect(this.masterGain);
        source.start();
    }

    // ============================================================
    // AMBIENT: Rain & Wind
    // ============================================================
    playRain() {
        if (!this.ctx) return;
        var bufferSize = this.ctx.sampleRate * 2;
        var buffer     = this.ctx.createBuffer(1, bufferSize, this.ctx.sampleRate);
        var data       = buffer.getChannelData(0);
        for (var i = 0; i < bufferSize; i++) data[i] = (Math.random() * 2 - 1) * 0.1;

        var source = this.ctx.createBufferSource();
        source.buffer = buffer;
        source.loop   = true;

        var filter = this.ctx.createBiquadFilter();
        filter.type           = 'lowpass';
        filter.frequency.value = 450;

        var gain       = this.ctx.createGain();
        gain.gain.value = 0;
        source.connect(filter);
        filter.connect(gain);
        gain.connect(this.masterGain);
        source.start();
        gain.gain.linearRampToValueAtTime(0.18, this.ctx.currentTime + 1.5);
        this.rainSource = source;
        this.rainGain   = gain;
    }

    stopRain() {
        if (this.rainSource) {
            try {
                this.rainGain.gain.exponentialRampToValueAtTime(0.001, this.ctx.currentTime + 0.8);
                var src = this.rainSource;
                setTimeout(() => { try { src.stop(); } catch(e) {} }, 850);
            } catch(e) {}
            this.rainSource = null;
        }
    }

    playWind() {
        if (!this.ctx) return;
        var bufferSize = this.ctx.sampleRate * 2;
        var buffer     = this.ctx.createBuffer(1, bufferSize, this.ctx.sampleRate);
        var data       = buffer.getChannelData(0);
        for (var i = 0; i < bufferSize; i++) data[i] = (Math.random() * 2 - 1) * 0.15;

        var source = this.ctx.createBufferSource();
        source.buffer = buffer;
        source.loop   = true;

        var filter = this.ctx.createBiquadFilter();
        filter.type   = 'bandpass';
        filter.frequency.value = 750;
        filter.Q.value = 0.5;

        var gain       = this.ctx.createGain();
        gain.gain.value = 0;
        source.connect(filter);
        filter.connect(gain);
        gain.connect(this.masterGain);
        source.start();
        gain.gain.linearRampToValueAtTime(0.12, this.ctx.currentTime + 2);
        this.windSource = source;
        this.windGain   = gain;
    }

    stopWind() {
        if (this.windSource) {
            try {
                this.windGain.gain.exponentialRampToValueAtTime(0.001, this.ctx.currentTime + 0.8);
                var src = this.windSource;
                setTimeout(() => { try { src.stop(); } catch(e) {} }, 850);
            } catch(e) {}
            this.windSource = null;
        }
    }

    // ============================================================
    // 8-BIT SOUND EFFECTS
    // ============================================================

    // Thunder — deep synthesized low-frequency rumble using BiquadFilter lowpass & sawtooth
    playThunder() {
        if (!this.ctx) return;
        try {
            var now = this.ctx.currentTime;
            var dur = 1.6;
            var bufSize = Math.floor(this.ctx.sampleRate * dur);
            var buf = this.ctx.createBuffer(1, bufSize, this.ctx.sampleRate);
            var data = buf.getChannelData(0);
            for (var i = 0; i < bufSize; i++) data[i] = (Math.random() * 2 - 1);

            var source = this.ctx.createBufferSource();
            source.buffer = buf;

            var filter = this.ctx.createBiquadFilter();
            filter.type = 'lowpass';
            filter.frequency.setValueAtTime(160, now);
            filter.frequency.exponentialRampToValueAtTime(35, now + dur);

            var gain = this.ctx.createGain();
            gain.gain.setValueAtTime(0.35, now);
            gain.gain.exponentialRampToValueAtTime(0.001, now + dur);

            source.connect(filter);
            filter.connect(gain);
            gain.connect(this.masterGain);
            source.start(now);
        } catch (e) {}

        this.playTone(65, 0.9, 'sawtooth', 0.28, { sweep: 0.45 });
        setTimeout(() => this.playTone(45, 1.1, 'sawtooth', 0.24, { sweep: 0.35 }), 120);
    }

    // Radio signal beep — two-tone ascending chirp
    playSignalBeep() {
        this.playTone(880,  0.12, 'square', 0.18, { attack: 0.002, decay: 0.02, sustain: 0.8, release: 0.05, sweep: 1.25 });
        setTimeout(() => this.playTone(1320, 0.12, 'square', 0.15, { attack: 0.002, sweep: 1.1 }), 140);
    }

    // LoRa Mesh Packet Relay Chirp — crisp high-tech relay chime
    playPacketRelayChirp() {
        this.playTone(950, 0.08, 'square', 0.16, { attack: 0.001, sweep: 1.3 });
        setTimeout(() => this.playTone(1420, 0.09, 'square', 0.14, { attack: 0.001, sweep: 1.15 }), 75);
    }

    // Message transmitted — ascending 3-note arpeggio (classic 8-bit send)
    playMessageSent() {
        var notes = [523, 659, 784];
        notes.forEach((n, i) => {
            setTimeout(() => this.playTone(n, 0.1, 'square', 0.18, { attack: 0.002, decay: 0.04, sustain: 0.6, release: 0.04 }), i * 80);
        });
    }

    // Success — 5-note fanfare arpeggio (classic 8-bit win jingle)
    playSuccess() {
        var fanfare = [523, 659, 784, 1046, 1318];
        fanfare.forEach((n, i) => {
            setTimeout(() => this.playTone(n, 0.18, 'square', 0.2, { attack: 0.003, decay: 0.05, sustain: 0.7, release: 0.06 }), i * 100);
        });
    }

    // Jeepney horn — two-tone honk
    playJeepneyHorn() {
        this.playTone(440, 0.18, 'square', 0.22, { attack: 0.01, decay: 0.05, sustain: 0.9, release: 0.06 });
        setTimeout(() => this.playTone(330, 0.22, 'square', 0.22, { attack: 0.01, sustain: 0.9, release: 0.08 }), 180);
    }

    // Distress — low descending wail
    playDistress() {
        this.playTone(260, 0.35, 'sawtooth', 0.18, { attack: 0.01, decay: 0.08, sustain: 0.75, release: 0.12, sweep: 0.65 });
        setTimeout(() => this.playTone(200, 0.4, 'sawtooth', 0.15, { sweep: 0.55 }), 320);
    }

    // Uplifting — fast rising arpeggio (used in credits)
    playUplifting() {
        var notes = [523, 587, 659, 784, 880, 1046];
        notes.forEach((note, i) => {
            setTimeout(() => this.playTone(note, 0.22, 'square', 0.18, { attack: 0.003, decay: 0.04, sustain: 0.65, release: 0.06 }), i * 110);
        });
    }

    // Click — single sharp blip
    playClick() {
        this.playTone(1400, 0.04, 'square', 0.12, { attack: 0.001, decay: 0.01, sustain: 0.3, release: 0.02 });
    }

    // Spark — connection established zap
    playSpark() {
        this.playNoise(0.06, 0.18, 2000);
        setTimeout(() => this.playTone(2200, 0.06, 'square', 0.1, { sweep: 0.5 }), 30);
        setTimeout(() => this.playNoise(0.05, 0.12, 3000), 70);
    }

    // Power up — ascending sweep (used when dongle connects)
    playPowerUp() {
        this.playTone(220, 0.4, 'square', 0.2, { attack: 0.01, decay: 0.05, sustain: 0.85, release: 0.1, sweep: 4 });
        setTimeout(() => this.playTone(880, 0.2, 'square', 0.15, { attack: 0.01, sweep: 1.5 }), 250);
    }

    // SOS blip — urgent tri-tone (Morse-ish)
    playSOS() {
        var pattern = [880, 880, 880, 660, 660, 660, 880, 880, 880];
        var timing  = [0, 120, 240, 480, 600, 720, 960, 1080, 1200];
        pattern.forEach((n, i) => {
            setTimeout(() => this.playTone(n, 0.1, 'square', 0.2, { attack: 0.002, release: 0.03 }), timing[i]);
        });
    }

    // ============================================================
    // MUSIC SYSTEM
    // ============================================================
    stopMusic() {
        if (this.musicInterval) { clearInterval(this.musicInterval); this.musicInterval = null; }
        this.currentMusic = null;
    }

    crossfadeToMusic(trackName, fadeDuration) {
        fadeDuration = fadeDuration || 700;
        if (this.currentMusic === trackName) return;
        if (!this.masterGain || !this.ctx) {
            this.stopMusic();
            this['playMusic' + trackName.charAt(0).toUpperCase() + trackName.slice(1)]();
            return;
        }
        var origVol = this.masterVolume;
        this.masterGain.gain.linearRampToValueAtTime(0.01, this.ctx.currentTime + fadeDuration / 1000);
        setTimeout(() => {
            this.stopMusic();
            this.masterGain.gain.linearRampToValueAtTime(origVol, this.ctx.currentTime + fadeDuration / 1000);
            this['playMusic' + trackName.charAt(0).toUpperCase() + trackName.slice(1)]();
        }, fadeDuration);
    }

    // Play a sequence of {freq, time, dur} notes
    playNoteSequence(notes, baseTime, waveType, volume, options) {
        notes.forEach(note => {
            if (note.freq > 0) {
                setTimeout(() => {
                    this.playTone(
                        note.freq,
                        note.dur || 0.14,
                        waveType || 'square',
                        volume   || 0.1,
                        options  || { attack: 0.003, decay: 0.04, sustain: 0.65, release: 0.05 }
                    );
                }, note.time * baseTime);
            }
        });
    }

    // ============================================================
    // TRACK 1: CALM — Peaceful village (pentatonic 8-bit)
    // ============================================================
    playMusicCalm() {
        this.stopMusic();
        this.currentMusic = 'calm';
        // Melody: C E G A G E C pentatonic, brighter 8-bit feel
        var melody = [
            { freq: 523,  time: 0,   dur: 0.18 },  // C5
            { freq: 659,  time: 1,   dur: 0.18 },  // E5
            { freq: 784,  time: 2,   dur: 0.18 },  // G5
            { freq: 880,  time: 3,   dur: 0.25 },  // A5
            { freq: 784,  time: 4,   dur: 0.18 },  // G5
            { freq: 659,  time: 5,   dur: 0.18 },  // E5
            { freq: 523,  time: 6,   dur: 0.35 },  // C5
            { freq: 0,    time: 7,   dur: 0.1  }
        ];
        // Harmony: thirds below melody
        var harmony = [
            { freq: 392,  time: 0,   dur: 0.18 },  // G4
            { freq: 523,  time: 1,   dur: 0.18 },  // C5
            { freq: 659,  time: 2,   dur: 0.18 },  // E5
            { freq: 0,    time: 3,   dur: 0.1  },
            { freq: 659,  time: 4,   dur: 0.18 },
            { freq: 523,  time: 5,   dur: 0.18 },
            { freq: 392,  time: 6,   dur: 0.35 },
            { freq: 0,    time: 7,   dur: 0.1  }
        ];
        // Bass: root + fifth bounce
        var bass = [
            { freq: 131, time: 0, dur: 0.28 },
            { freq: 196, time: 2, dur: 0.28 },
            { freq: 131, time: 4, dur: 0.28 },
            { freq: 196, time: 6, dur: 0.28 }
        ];
        var beatTime = 340;
        this.musicInterval = setInterval(() => {
            if (this.currentMusic !== 'calm') return;
            this.playNoteSequence(melody,  beatTime, 'square',   0.07, { attack: 0.003, decay: 0.04, sustain: 0.65, release: 0.05 });
            this.playNoteSequence(harmony, beatTime, 'square',   0.04, { attack: 0.003, decay: 0.04, sustain: 0.5,  release: 0.04 });
            this.playNoteSequence(bass,    beatTime, 'triangle', 0.1,  { attack: 0.005, decay: 0.06, sustain: 0.7,  release: 0.06 });
        }, beatTime * 8);
    }

    // ============================================================
    // TRACK 2: TENSE — Typhoon danger (minor dissonant)
    // ============================================================
    playMusicTense() {
        this.stopMusic();
        this.currentMusic = 'tense';
        // Descending minor line with chromatic steps
        var melody = [
            { freq: 330, time: 0, dur: 0.13 },  // E4
            { freq: 311, time: 1, dur: 0.13 },  // Eb4
            { freq: 294, time: 2, dur: 0.13 },  // D4
            { freq: 277, time: 3, dur: 0.18 },  // Db4
            { freq: 262, time: 4, dur: 0.13 },  // C4
            { freq: 247, time: 5, dur: 0.18 },  // B3
            { freq: 262, time: 6, dur: 0.13 },  // C4
            { freq: 0,   time: 7, dur: 0.13 }
        ];
        // Stab chords (square + sawtooth layer)
        var stabs = [
            { freq: 220, time: 0, dur: 0.08 },
            { freq: 220, time: 2, dur: 0.08 },
            { freq: 196, time: 4, dur: 0.08 },
            { freq: 196, time: 6, dur: 0.12 }
        ];
        // Low bass rumble
        var bass = [
            { freq: 110, time: 0, dur: 0.18 },
            { freq: 104, time: 2, dur: 0.18 },
            { freq: 98,  time: 4, dur: 0.18 },
            { freq: 92,  time: 6, dur: 0.25 }
        ];
        var beatTime = 270;
        this.musicInterval = setInterval(() => {
            if (this.currentMusic !== 'tense') return;
            this.playNoteSequence(melody, beatTime, 'sawtooth', 0.055, { attack: 0.003, decay: 0.05, sustain: 0.6, release: 0.04 });
            this.playNoteSequence(stabs,  beatTime, 'square',   0.07,  { attack: 0.002, decay: 0.03, sustain: 0.4, release: 0.02 });
            this.playNoteSequence(bass,   beatTime, 'square',   0.08,  { attack: 0.005, decay: 0.08, sustain: 0.7, release: 0.06 });
            // 8-bit noise kick on beats 1 and 5
            setTimeout(() => this.playNoise(0.06, 0.08, 100), 0);
            setTimeout(() => this.playNoise(0.06, 0.06, 100), beatTime * 4);
        }, beatTime * 8);
    }

    // ============================================================
    // TRACK 3: HOPE — Solution / rescue (ascending major)
    // ============================================================
    playMusicHope() {
        this.stopMusic();
        this.currentMusic = 'hope';
        var melody = [
            { freq: 392, time: 0, dur: 0.18 },  // G4
            { freq: 440, time: 1, dur: 0.18 },  // A4
            { freq: 523, time: 2, dur: 0.18 },  // C5
            { freq: 587, time: 3, dur: 0.25 },  // D5
            { freq: 659, time: 4, dur: 0.18 },  // E5
            { freq: 587, time: 5, dur: 0.18 },  // D5
            { freq: 523, time: 6, dur: 0.35 },  // C5
            { freq: 0,   time: 7, dur: 0.1  }
        ];
        // Counter-melody (triangle wave — softer layer)
        var counter = [
            { freq: 0,   time: 0, dur: 0.1  },
            { freq: 784, time: 2, dur: 0.18 },  // G5
            { freq: 0,   time: 3, dur: 0.1  },
            { freq: 880, time: 4, dur: 0.18 },  // A5
            { freq: 0,   time: 5, dur: 0.1  },
            { freq: 784, time: 6, dur: 0.35 }
        ];
        var bass = [
            { freq: 196, time: 0, dur: 0.28 },
            { freq: 262, time: 2, dur: 0.28 },
            { freq: 330, time: 4, dur: 0.28 },
            { freq: 262, time: 6, dur: 0.28 }
        ];
        var beatTime = 310;
        this.musicInterval = setInterval(() => {
            if (this.currentMusic !== 'hope') return;
            this.playNoteSequence(melody,  beatTime, 'square',   0.065, { attack: 0.003, decay: 0.05, sustain: 0.65, release: 0.05 });
            this.playNoteSequence(counter, beatTime, 'triangle', 0.05,  { attack: 0.005, decay: 0.04, sustain: 0.5,  release: 0.04 });
            this.playNoteSequence(bass,    beatTime, 'triangle', 0.1,   { attack: 0.005, decay: 0.06, sustain: 0.7,  release: 0.06 });
        }, beatTime * 8);
    }

    // ============================================================
    // TRACK 4: VICTORY — Triumphant fanfare (full 8-bit orchestra)
    // ============================================================
    playMusicVictory() {
        this.stopMusic();
        this.currentMusic = 'victory';
        // Lead fanfare
        var melody = [
            { freq: 523, time: 0, dur: 0.14 },  // C5
            { freq: 523, time: 1, dur: 0.14 },
            { freq: 523, time: 2, dur: 0.14 },
            { freq: 659, time: 3, dur: 0.28 },  // E5
            { freq: 784, time: 4, dur: 0.14 },  // G5
            { freq: 784, time: 5, dur: 0.14 },
            { freq: 880, time: 6, dur: 0.35 },  // A5
            { freq: 0,   time: 7, dur: 0.1  }
        ];
        // Harmony (a third below)
        var harmony = [
            { freq: 392, time: 0, dur: 0.14 },
            { freq: 392, time: 1, dur: 0.14 },
            { freq: 392, time: 2, dur: 0.14 },
            { freq: 523, time: 3, dur: 0.28 },
            { freq: 659, time: 4, dur: 0.14 },
            { freq: 659, time: 5, dur: 0.14 },
            { freq: 784, time: 6, dur: 0.35 },
            { freq: 0,   time: 7, dur: 0.1  }
        ];
        // Octave bass walk
        var bass = [
            { freq: 131, time: 0, dur: 0.2 },
            { freq: 165, time: 2, dur: 0.2 },
            { freq: 196, time: 4, dur: 0.2 },
            { freq: 262, time: 6, dur: 0.35 }
        ];
        var beatTime = 370;
        this.musicInterval = setInterval(() => {
            if (this.currentMusic !== 'victory') return;
            this.playNoteSequence(melody,  beatTime, 'square',   0.08,  { attack: 0.003, decay: 0.05, sustain: 0.7,  release: 0.06 });
            this.playNoteSequence(harmony, beatTime, 'square',   0.045, { attack: 0.003, decay: 0.04, sustain: 0.55, release: 0.04 });
            this.playNoteSequence(bass,    beatTime, 'triangle', 0.1,   { attack: 0.005, decay: 0.06, sustain: 0.7,  release: 0.06 });
            // 8-bit noise snare on beats 3 and 7
            setTimeout(() => this.playNoise(0.05, 0.07, 1200), beatTime * 2);
            setTimeout(() => this.playNoise(0.05, 0.07, 1200), beatTime * 6);
        }, beatTime * 8);
    }
}

var soundManager = new SoundManager();
