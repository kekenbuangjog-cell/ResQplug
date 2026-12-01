/* ============================================================
   scroll-reveal.js — reveal elements on scroll
   Uses IntersectionObserver; falls back to showing all.
   ============================================================ */
(function () {
    'use strict';

    function init() {
        var items = document.querySelectorAll('[data-rq-reveal]');
        if (!items.length) {
            return;
        }

        var reduceMotion = window.matchMedia('(prefers-reduced-motion: reduce)').matches;

        if (reduceMotion || !('IntersectionObserver' in window)) {
            Array.prototype.forEach.call(items, function (el) {
                el.classList.add('is-visible');
            });
            return;
        }

        var observer = new IntersectionObserver(function (entries) {
            entries.forEach(function (entry) {
                if (entry.isIntersecting) {
                    entry.target.classList.add('is-visible');
                    observer.unobserve(entry.target);
                }
            });
        }, { threshold: 0 });

        Array.prototype.forEach.call(items, function (el) {
            observer.observe(el);
            // Immediate reveal for elements already in viewport
            var rect = el.getBoundingClientRect();
            if (rect.top < window.innerHeight && rect.bottom >= 0) {
                el.classList.add('is-visible');
                observer.unobserve(el);
            }
        });
    }

    window.RQReveal = { init: init };
})();
