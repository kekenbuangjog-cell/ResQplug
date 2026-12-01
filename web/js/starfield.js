/* ============================================================
   starfield.js — Android StarfieldView parity:
     - 4 depth layers (1-4px stars)
     - 7 neon colors, twinkling, glow/bloom
     - Shooting stars with trails
     - Respects prefers-reduced-motion
   ============================================================ */
(function () {
    'use strict';

    var canvas, ctx, reduceMotion, stars = [], shootingStars = [], width = 0, height = 0, rafId = null, tickCount = 0;

    // Android StarfieldView neon palette
    var neonColors = [
        '#FF1493', // deep pink
        '#00FFFF', // cyan
        '#F1C40F', // yellow
        '#00FF88', // green
        '#FF6B9D', // soft pink
        '#7DF9FF', // electric blue
        '#FFE066'  // warm yellow
    ];

    // Star data class
    function makeStar(x, y, size, color, alpha, driftSpeed, twinkle, twinklePhase, bright, hasGlow) {
        return { x: x, currentY: y, size: size, color: color, alpha: alpha, driftSpeed: driftSpeed, twinkle: twinkle, twinklePhase: twinklePhase, bright: bright, hasGlow: hasGlow };
    }

    // Shooting star data class
    function makeShootingStar(x, y, speedX, speedY, alpha, life, maxLife) {
        return { x: x, y: y, speedX: speedX, speedY: speedY, alpha: alpha, life: life, maxLife: maxLife };
    }

    function buildStars() {
        var count = 80; // Fixed star count across 4 depth layers
        stars = [];
        shootingStars = [];

        // 4 depth layer configs: [count, minSize, maxSize, minAlpha, maxAlpha]
        var layerCounts = [30, 30, 15, 5];
        var layerMinSizes = [1, 2, 3, 4];
        var layerMaxSizes = [1, 2, 3, 4];
        var layerMinAlpha = [40, 100, 180, 220];
        var layerMaxAlpha = [80, 180, 240, 255];

        for (var layer = 0; layer < layerCounts.length; layer++) {
            var count = layerCounts[layer];
            var minSize = layerMinSizes[layer];
            var maxSize = layerMaxSizes[layer];
            var minAlpha = layerMinAlpha[layer];
            var maxAlpha = layerMaxAlpha[layer];

            for (var i = 0; i < count; i++) {
                var x = Math.random() * (width - maxSize);
                var startY = Math.random() * height;
                var size = minSize + Math.random() * (maxSize - minSize);
                var colorIdx = Math.floor(Math.random() * neonColors.length);
                var color = neonColors[colorIdx];
                var alpha = (minAlpha + Math.random() * (maxAlpha - minAlpha)) / 255; // Normalize to 0-1 (full brightness)
                var driftSpeed = 0.1 + Math.random() * 0.15; // 0.1-0.25 px/tick
                var twinkle = Math.random() < 0.25; // 25% twinkle
                var twinklePhase = Math.floor(Math.random() * 16);
                var hasGlow = size >= 3;

                stars.push(makeStar(x, startY, size, color, alpha, driftSpeed, twinkle, twinklePhase, true, hasGlow));
            }
        }
    }

    function resize() {
        var dpr = Math.min(window.devicePixelRatio || 1, 2);
        width = canvas.clientWidth || window.innerWidth || 800;
        height = canvas.clientHeight || window.innerHeight || 600;
        canvas.width = Math.floor(width * dpr);
        canvas.height = Math.floor(height * dpr);
        ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
        buildStars();
    }

    function drawStar(s) {
        ctx.globalAlpha = s.alpha;
        ctx.fillStyle = s.color;
        ctx.fillRect(Math.round(s.x), Math.round(s.currentY), s.size, s.size);
        // Glow for bright large stars
        if (s.hasGlow && s.bright) {
            var glowAlpha = s.alpha * 0.25;
            ctx.fillStyle = s.color;
            ctx.globalAlpha = glowAlpha;
            ctx.fillRect(
                Math.round(s.x - s.size * 1.5),
                Math.round(s.currentY - s.size * 1.5),
                Math.round(s.size * 4),
                Math.round(s.size * 4)
            );
        }
        ctx.globalAlpha = 1;
    }

    function drawShootingStar(ss) {
        var segments = 6;
        for (var i = 0; i < segments; i++) {
            var segAlpha = ss.alpha * (1 - i / segments) * 0.6;
            ctx.globalAlpha = segAlpha;
            ctx.fillStyle = '#CCF8FF';
            ctx.fillRect(
                Math.round(ss.x - ss.speedX * i * 0.5),
                Math.round(ss.y - ss.speedY * i * 0.5),
                Math.round(2 - i * 0.2),
                Math.round(2 - i * 0.2)
            );
        }
        ctx.globalAlpha = ss.alpha;
        ctx.fillStyle = '#FFFFFF';
        ctx.fillRect(Math.round(ss.x), Math.round(ss.y), 3, 3);
        ctx.globalAlpha = 1;
    }

    function tick() {
        tickCount++;

        // Drift stars downward
        for (var i = 0; i < stars.length; i++) {
            var s = stars[i];
            s.currentY += s.driftSpeed;
            if (s.currentY > height) {
                s.currentY = -s.size;
                s.x = Math.random() * width;
            }
        }

        // Twinkle stars with phase offsets
        for (var i = 0; i < stars.length; i++) {
            var s = stars[i];
            if (s.twinkle) {
                s.twinklePhase++;
                s.bright = (Math.floor(s.twinklePhase / 8) % 2) === 0;
            }
        }

        // Spawn shooting stars randomly (20% every 40 ticks)
        if (tickCount % 40 === 0 && shootingStars.length < 2) {
            if (Math.random() < 0.20) {
                var rng = Math;
                var startX = rng.random() * width * 0.7;
                var startY = rng.random() * height * 0.5;
                var speed = 4 + rng.random() * 3;
                var angle = 0.3 + rng.random() * 0.4;
                var speedX = speed * Math.cos(angle);
                var speedY = speed * Math.sin(angle);
                shootingStars.push(makeShootingStar(startX, startY, speedX, speedY, 1, 8 + Math.floor(rng.random() * 7), 16));
            }
        }

        // Update shooting stars
        var newShootingStars = [];
        for (var i = 0; i < shootingStars.length; i++) {
            var ss = shootingStars[i];
            ss.x += ss.speedX;
            ss.y += ss.speedY;
            ss.life--;
            ss.alpha = (ss.life / ss.maxLife);
            if (ss.life > 0 && ss.x <= width + 50 && ss.y <= height + 50) {
                newShootingStars.push(ss);
            }
        }
        shootingStars = newShootingStars;

        // Clear and draw
        ctx.clearRect(0, 0, width, height);

        // Draw stars by layer (far to near)
        var layer1Stars = stars.filter(function (s) { return s.size <= 1 && !s.hasGlow; });
        for (var i = 0; i < layer1Stars.length; i++) {
            drawStar(layer1Stars[i]);
        }

        var layer2Stars = stars.filter(function (s) { return s.size > 1 && s.size <= 2; });
        for (var i = 0; i < layer2Stars.length; i++) {
            drawStar(layer2Stars[i]);
        }

        var layer3Stars = stars.filter(function (s) { return s.size > 2 && s.size <= 3; });
        for (var i = 0; i < layer3Stars.length; i++) {
            drawStar(layer3Stars[i]);
        }

        var layer4Stars = stars.filter(function (s) { return s.size > 3; });
        for (var i = 0; i < layer4Stars.length; i++) {
            drawStar(layer4Stars[i]);
        }

        // Draw shooting stars (on top)
        for (var i = 0; i < shootingStars.length; i++) {
            drawShootingStar(shootingStars[i]);
        }

        tickCount++;
        rafId = window.requestAnimationFrame(tick);
    }

    function init() {
        // Cancel any existing animation before restarting
        if (rafId) {
            window.cancelAnimationFrame(rafId);
            rafId = null;
        }

        canvas = document.getElementById('rq-starfield');
        if (!canvas || !canvas.getContext) {
            console.warn('[ResQPlug] starfield.js: canvas element not found');
            return;
        }
        ctx = canvas.getContext('2d');
        if (!ctx) {
            console.warn('[ResQPlug] starfield.js: canvas context not available');
            return;
        }

        reduceMotion = window.matchMedia('(prefers-reduced-motion: reduce)').matches;

        // Always draw initial frame (even with reduced motion)
        resize();
        buildStars();
        ctx.clearRect(0, 0, width, height);
        for (var i = 0; i < stars.length; i++) {
            drawStar(stars[i]);
        }

        if (!reduceMotion) {
            rafId = window.requestAnimationFrame(tick);
        }

        window.addEventListener('resize', function () {
            if (rafId) {
                window.cancelAnimationFrame(rafId);
                rafId = null;
            }
            resize();
            buildStars();
            ctx.clearRect(0, 0, width, height);
            for (var i = 0; i < stars.length; i++) {
                drawStar(stars[i]);
            }
        });
    }

    // Auto-initialize on load (independent of main.js)
    init();

    window.RQStarfield = { init: init };
})();