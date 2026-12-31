/* Android WebView adapter: retain the website SpeechSynthesis API using Android Korean TTS. */
(function () {
  if (!window.AndroidBridge) return;
  var sequence = 0;
  var utterances = Object.create(null);
  function NativeUtterance(text) {
    this.text = text || "";
    this.lang = "ko-KR";
    this.rate = 1;
    this.pitch = 1;
    this.volume = 1;
    this.onstart = null;
    this.onend = null;
    this.onerror = null;
    this._nativeId = "hangeul-tts-" + (++sequence);
    utterances[this._nativeId] = this;
  }
  window.SpeechSynthesisUtterance = NativeUtterance;
  window.__hangeulNativeSpeech = function (eventName, id) {
    var utterance = utterances[id];
    if (!utterance) return;
    var handler = utterance["on" + eventName];
    if (typeof handler === "function") {
      try { handler.call(utterance, { type: eventName, utterance: utterance }); } catch (_) {}
    }
    if (eventName === "end" || eventName === "error") delete utterances[id];
  };
  try {
    Object.defineProperty(navigator, "clipboard", {
      configurable: true,
      value: {
        writeText: function (text) {
          window.AndroidBridge.copyText(String(text));
          return Promise.resolve();
        }
      }
    });
  } catch (_) {}
  var speech = {
    speak: function (utterance) {
      if (!utterance) return;
      if (!utterance._nativeId) {
        utterance._nativeId = "hangeul-tts-" + (++sequence);
        utterances[utterance._nativeId] = utterance;
      }
      window.AndroidBridge.speak(utterance._nativeId, String(utterance.text || ""), Number(utterance.rate || 1));
    },
    cancel: function () { window.AndroidBridge.cancelSpeech(); },
    pause: function () {},
    resume: function () {},
    getVoices: function () { return [{ name: "Android Korean TTS", lang: "ko-KR", default: true }]; },
    get speaking() { return false; },
    get pending() { return false; },
    get paused() { return false; }
  };
  try {
    Object.defineProperty(window, "speechSynthesis", { configurable: true, value: speech });
  } catch (_) {
    window.speechSynthesis = speech;
  }
})();
