/* Extracted verbatim from c-trailhead.html lines 999-1084.
   Standalone packaging: exposes window.TrailheadAudioKit.
   Sounds are synthesized on demand with Web Audio; there are no audio files
   in the source artifact. Requires a user gesture before audio can start. */
(function (global) {
  function storeGet(k, d) {
    try {
      var v = localStorage.getItem(k);
      return v === null ? d : v;
    } catch (e) {
      return d;
    }
  }

  var AudioKit = (function () {
    var ctx = null;
    function muted() { return storeGet('tr-sound', 'on') === 'off'; }
    function ac() {
      if (!ctx) {
        var C = window.AudioContext || window.webkitAudioContext;
        if (!C) return null;
        ctx = new C();
      }
      if (ctx.state === 'suspended') ctx.resume();
      return ctx;
    }
    function noiseBuf(c, dur) {
      var b = c.createBuffer(1, Math.max(1, Math.floor(c.sampleRate * dur)), c.sampleRate);
      var d = b.getChannelData(0);
      for (var i = 0; i < d.length; i++) d[i] = Math.random() * 2 - 1;
      return b;
    }
    function out(c) {
      var g = c.createGain();
      g.gain.value = 0.5;
      g.connect(c.destination);
      return g;
    }
    function env(g, t, a, d, peak) {
      g.gain.setValueAtTime(0.0001, t);
      g.gain.exponentialRampToValueAtTime(peak, t + a);
      g.gain.exponentialRampToValueAtTime(0.0001, t + a + d);
    }
    function tone(c, o) {
      var t = c.currentTime + (o.delay || 0);
      var osc = c.createOscillator();
      var g = c.createGain();
      osc.type = o.type || 'sine';
      osc.frequency.setValueAtTime(o.f0 || 440, t);
      if (o.f1 && o.f1 !== o.f0) osc.frequency.exponentialRampToValueAtTime(Math.max(o.f1, 1), t + (o.dur || .15));
      env(g, t, .006, o.dur || .15, o.peak || .16);
      osc.connect(g).connect(out(c));
      osc.start(t);
      osc.stop(t + (o.dur || .15) + .05);
    }
    function noise(c, o) {
      var t = c.currentTime + (o.delay || 0);
      var src = c.createBufferSource();
      src.buffer = noiseBuf(c, o.dur || .25);
      var f = c.createBiquadFilter();
      f.type = o.type || 'highpass';
      f.frequency.setValueAtTime(o.f0 || 400, t);
      if (o.f1 && o.f1 !== o.f0) f.frequency.exponentialRampToValueAtTime(Math.max(o.f1, 1), t + (o.dur || .25));
      f.Q.value = o.q || .8;
      var g = c.createGain();
      env(g, t, .005, o.dur || .25, o.peak || .18);
      src.connect(f).connect(g).connect(out(c));
      src.start(t);
    }
    var sounds = {
      blip: function (c) { tone(c, { type: 'square', f0: 640, f1: 520, dur: .07, peak: .07 }); },
      tear: function (c) { noise(c, { type: 'highpass', f0: 500, f1: 3200, dur: .3, peak: .2 }); },
      chime: function (c) {
        tone(c, { type: 'sine', f0: 784, dur: .22, peak: .16 });
        tone(c, { type: 'sine', f0: 1175, dur: .28, peak: .12, delay: .08 });
      },
      coin: function (c) {
        tone(c, { type: 'triangle', f0: 1568, dur: .09, peak: .12 });
        tone(c, { type: 'triangle', f0: 2093, dur: .16, peak: .1, delay: .07 });
      },
      thud: function (c) {
        tone(c, { type: 'sine', f0: 130, f1: 42, dur: .3, peak: .22 });
        noise(c, { type: 'lowpass', f0: 420, f1: 120, dur: .18, peak: .16 });
      },
      stamp: function (c) {
        noise(c, { type: 'lowpass', f0: 900, f1: 300, dur: .08, peak: .2 });
        tone(c, { type: 'sine', f0: 95, f1: 60, dur: .16, peak: .22 });
      },
      whoosh: function (c) { noise(c, { type: 'bandpass', f0: 300, f1: 1800, dur: .45, peak: .18, q: 1.1 }); }
    };
    return {
      play: function (name, force) {
        if (!force && muted()) return;
        var c = ac();
        if (!c) return;
        var fn = sounds[name];
        if (fn) fn(c);
      }
    };
  })();

  global.TrailheadAudioKit = AudioKit;
})(window);
