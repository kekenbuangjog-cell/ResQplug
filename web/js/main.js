/* ============================================================
   main.js — entry point; initializes feature modules
   ============================================================ */
(function () {
    'use strict';

    function boot() {
        if (window.RQStarfield) {
            window.RQStarfield.init();
        }
        if (window.RQTyping) {
            window.RQTyping.init();
        }
        if (window.RQReveal) {
            window.RQReveal.init();
        }
    }

    if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', boot);
    } else {
        boot();
    }
})();