/* ============================================================
   typing.js — typewriter effect for the hero tagline
   Respects reduced motion (shows full text immediately).
   ============================================================ */
(function () {
    'use strict';

    function init() {
        var el = document.querySelector('[data-rq-typing]');
        if (!el) {
            return;
        }

        var text = el.getAttribute('data-rq-typing') || '';
        var reduceMotion = window.matchMedia('(prefers-reduced-motion: reduce)').matches;

        if (reduceMotion) {
            el.textContent = text;
            return;
        }

        el.textContent = '';
        var index = 0;

        function type() {
            if (index < text.length) {
                el.textContent += text.charAt(index);
                index++;
                window.setTimeout(type, 55);
            }
        }

        window.setTimeout(type, 400);
    }

    window.RQTyping = { init: init };
})();
