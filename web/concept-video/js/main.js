// ============================================================
// ResQPlug Concept Video — Improved Version
// University of Cebu Banilad | Capstone 2026-2027
// ============================================================

var GAME_WIDTH  = 960;
var GAME_HEIGHT = 540;

// ============================================================
// SCENE REGISTRY — for progress bar & navigation
// ============================================================
var SCENE_ORDER = [
    'Scene1PeacefulMorning',
    'Scene2TyphoonApproaches',
    'Scene3CommBlackout',
    'Scene4ResQPlugIntro',
    'Scene4_5BeforeAfter',
    'Scene5MeshNetwork',
    'Scene6PriorityMessaging',
    'Scene7RescueCoord',
    'Scene7_5TechnicalDiagram',
    'Scene8Resolution',
    'Scene9Credits'
];

var SCENE_TOTAL = SCENE_ORDER.length;

function updateProgressBar(index) {
    var bar   = document.getElementById('progress-bar');
    var label = document.getElementById('scene-label');
    if (bar && label) {
        var pct = ((index + 1) / SCENE_TOTAL) * 100;
        bar.style.width = pct + '%';
        label.textContent = 'Scene ' + (index + 1) + ' of ' + SCENE_TOTAL;
    }
    var select = document.getElementById('scene-select');
    if (select && SCENE_ORDER[index]) {
        select.value = SCENE_ORDER[index];
    }
}

// ============================================================
// SceneBase — shared helpers for all scenes
// ============================================================
class SceneBase extends Phaser.Scene {

    transitionTo(nextScene, delay, r, g, b) {
        delay = delay || 6000;
        r = r || 0; g = g || 0; b = b || 0;
        this.time.delayedCall(delay, () => {
            this.cameras.main.fadeOut(1000, r, g, b);
            this.time.delayedCall(1000, () => this.scene.start(nextScene));
        });
    }

    addGroundTiles(key, alpha) {
        key   = key   || 'ground_tile';
        alpha = alpha !== undefined ? alpha : 1;
        for (var i = 0; i < 30; i++) {
            this.add.image(i * 32 + 16, GAME_HEIGHT - 16, key).setAlpha(alpha);
        }
    }

    addRoadPavement(y) {
        y = y || GAME_HEIGHT - 28;
        for (var i = 0; i < 16; i++) {
            this.add.image(i * 64 + 32, y, 'road_pavement');
        }
    }

    addMountainBackdrop(y, alpha, tint) {
        var m1 = this.add.image(GAME_WIDTH / 2, y || (GAME_HEIGHT - 180), 'mountain_bg').setAlpha(alpha || 0.45);
        if (tint) m1.setTint(tint);
        return m1;
    }

    addElectricPoles(positions, yOffset) {
        if (!Array.isArray(positions)) positions = [120, 480, 840];
        yOffset = yOffset || (GAME_HEIGHT - 100);
        var poles = [];
        positions.forEach(x => {
            var pole = this.add.image(x, yOffset, 'electric_pole').setDisplaySize(28, 120);
            poles.push(pole);

            // Circular barangay utility power meter cluster on pole
            var meterBg = this.add.circle(x - 5, yOffset + 14, 4.5, 0x222222).setStrokeStyle(1.2, 0x888888);
            var meterDial = this.add.circle(x - 5, yOffset + 14, 2, 0xEEEEEE);
        });

        // Sagging power lines between poles
        var gfx = this.add.graphics();
        gfx.lineStyle(1.5, 0x1a1a2e, 0.7);
        for (var p = 0; p < positions.length - 1; p++) {
            var x1 = positions[p], x2 = positions[p + 1];
            var y1 = yOffset - 48, y2 = yOffset - 48;
            var midX = (x1 + x2) / 2;
            var midY = y1 + 18; // sag

            // Upper sagging wire
            gfx.beginPath();
            gfx.moveTo(x1, y1);
            for (var i = 1; i <= 10; i++) {
                var t = i / 10, it = 1 - t;
                gfx.lineTo(it * it * x1 + 2 * it * t * midX + t * t * x2, it * it * y1 + 2 * it * t * midY + t * t * y2);
            }
            gfx.strokePath();

            // Lower sagging wire
            gfx.beginPath();
            gfx.moveTo(x1, y1 + 8);
            for (var i = 1; i <= 10; i++) {
                var t = i / 10, it = 1 - t;
                gfx.lineTo(it * it * x1 + 2 * it * t * midX + t * t * x2, it * it * (y1 + 8) + 2 * it * t * (midY + 10) + t * t * (y2 + 8));
            }
            gfx.strokePath();
        }
        return poles;
    }

    addTree(x, y, scale) {
        scale = scale || 1;
        var tree = this.add.image(x, y, 'tree').setDisplaySize(32 * scale, 48 * scale);
        tree.setOrigin(0.5, 1);
        tree.y += (48 * scale) / 2;
        this.tweens.add({
            targets: tree,
            angle: { from: -2.5, to: 2.5 },
            duration: 2500 + Math.random() * 800,
            yoyo: true,
            repeat: -1,
            ease: 'Sine.easeInOut'
        });
        return tree;
    }

    addPalmTree(x, y, scale) {
        scale = scale || 1;
        var palm = this.add.image(x, y, 'palm_tree').setDisplaySize(48 * scale, 72 * scale);
        palm.setOrigin(0.5, 1);
        palm.y += (72 * scale) / 2;
        this.tweens.add({
            targets: palm,
            angle: { from: -3, to: 3 },
            duration: 2200,
            yoyo: true,
            repeat: -1,
            ease: 'Sine.easeInOut'
        });
        return palm;
    }

    addStreetlamp(x, y) {
        var container = this.add.container(x, y);
        var lamp = this.add.image(0, 0, 'streetlamp').setDisplaySize(24, 90);
        var glow = this.add.circle(6, -38, 26, 0xFFEB3B, 0.18);
        this.tweens.add({
            targets: glow,
            alpha: { from: 0.12, to: 0.30 },
            scaleX: { from: 0.95, to: 1.1 },
            scaleY: { from: 0.95, to: 1.1 },
            duration: 1600,
            yoyo: true,
            repeat: -1,
            ease: 'Sine.easeInOut'
        });
        container.add([glow, lamp]);
        return { container, lamp, glow };
    }

    addSariSariStore(x, y) {
        var store = this.add.image(x, y, 'sari_sari_store').setDisplaySize(96, 80);
        this.tweens.add({
            targets: store,
            y: y - 1,
            duration: 2200,
            yoyo: true,
            repeat: -1,
            ease: 'Sine.easeInOut'
        });
        return store;
    }

    addBahayKubo(x, y) {
        var kubo = this.add.image(x, y, 'bahay_kubo').setDisplaySize(80, 70);
        this.tweens.add({
            targets: kubo,
            angle: { from: -0.6, to: 0.6 },
            duration: 2600,
            yoyo: true,
            repeat: -1,
            ease: 'Sine.easeInOut'
        });
        return kubo;
    }

    addPanaderia(x, y) {
        var shop = this.add.image(x, y, 'panaderia').setDisplaySize(84, 75);
        this.tweens.add({
            targets: shop,
            y: y - 1,
            duration: 2400,
            yoyo: true,
            repeat: -1,
            ease: 'Sine.easeInOut'
        });
        return shop;
    }

    addWelcomeArch(x, y) {
        return this.add.image(x, y, 'welcome_arch').setDisplaySize(220, 150);
    }

    addTricycle(x, y) {
        return this.add.image(x, y, 'tricycle').setDisplaySize(64, 38);
    }

    addBasketballHoop(x, y) {
        return this.add.image(x, y, 'basketball_hoop').setDisplaySize(32, 70);
    }

    addAspinDog(x, y) {
        var dog = this.add.image(x, y, 'aspin_dog').setDisplaySize(22, 14);
        this.tweens.add({
            targets: dog,
            scaleY: { from: 1, to: 1.08 },
            duration: 1200,
            yoyo: true,
            repeat: -1,
            ease: 'Sine.easeInOut'
        });
        this.tweens.add({
            targets: dog,
            angle: { from: -2, to: 2 },
            duration: 350,
            yoyo: true,
            repeat: -1,
            ease: 'Sine.easeInOut'
        });
        return dog;
    }

    addEvacSign(x, y) {
        return this.add.image(x, y, 'evac_sign').setDisplaySize(48, 40);
    }

    addSirenPole(x, y) {
        var container = this.add.container(x, y);
        var pole = this.add.image(0, 0, 'siren_pole').setDisplaySize(24, 80);
        var beacon = this.add.circle(0, -38, 4, 0xF39C12, 0.9);
        this.tweens.add({ targets: beacon, alpha: { from: 1, to: 0.2 }, scaleX: { from: 1, to: 1.5 }, scaleY: { from: 1, to: 1.5 }, duration: 250, yoyo: true, repeat: -1 });
        container.add([pole, beacon]);
        return container;
    }

    addReliefTable(x, y) {
        return this.add.image(x, y, 'relief_table').setDisplaySize(72, 40);
    }

    addCalamansiTree(x, y, scale) {
        scale = scale || 1;
        var tree = this.add.image(x, y, 'calamansi_tree').setDisplaySize(36 * scale, 52 * scale);
        tree.setOrigin(0.5, 1);
        tree.y += (52 * scale) / 2;
        this.tweens.add({
            targets: tree,
            angle: { from: -2.5, to: 2.5 },
            duration: 1900,
            yoyo: true,
            repeat: -1,
            ease: 'Sine.easeInOut'
        });
        return tree;
    }

    addTanodOutpost(x, y) {
        return this.add.image(x, y, 'tanod_outpost').setDisplaySize(72, 60);
    }

    addWatchTower(x, y) {
        return this.add.image(x, y, 'watch_tower').setDisplaySize(48, 96);
    }

    addRooster(x, y) {
        var rooster = this.add.image(x, y, 'rooster').setDisplaySize(14, 14);
        this.tweens.add({
            targets: rooster,
            angle: { from: -8, to: 12 },
            duration: 350 + Math.random() * 200,
            yoyo: true,
            repeat: -1,
            ease: 'Sine.easeInOut'
        });
        return rooster;
    }

    addTahoVendor(startX, endX, y, duration) {
        var container = this.add.container(startX, y);
        var vendor = this.add.image(0, 0, 'vendor').setDisplaySize(30, 46);
        // Bamboo shoulder yoke pole
        var pole = this.add.rectangle(0, -6, 52, 3, 0xD4AC0D);
        // Hanging silver aluminum taho buckets with lids
        var bucketFront = this.add.rectangle(24, 8, 12, 16, 0xBDC3C7).setStrokeStyle(1, 0x7F8C8D);
        var bucketBack  = this.add.rectangle(-24, 8, 12, 16, 0xBDC3C7).setStrokeStyle(1, 0x7F8C8D);
        container.add([vendor, pole, bucketBack, bucketFront]);

        // Walking translation across street
        this.tweens.add({ targets: container, x: endX, duration: duration, ease: 'Linear' });
        this.tweens.add({ targets: container, y: y - 3, angle: { from: -3, to: 3 }, duration: 240, yoyo: true, repeat: -1 });

        // Gentle steam puffs from hot sweet arnibal and warm silken tofu
        this.time.addEvent({
            delay: 320,
            callback: () => {
                if (container.active) {
                    var puff = this.add.circle(container.x + (Math.random() > 0.5 ? 24 : -24), container.y - 4, 3, 0xFFFFFF, 0.65);
                    this.tweens.add({
                        targets: puff,
                        y: puff.y - 18,
                        scale: 2.2,
                        alpha: 0,
                        duration: 650,
                        onComplete: () => puff.destroy()
                    });
                }
            },
            loop: true
        });
        return container;
    }

    addDriftingPetals(count) {
        count = count || 12;
        var petals = [];
        for (var p = 0; p < count; p++) {
            var petal = this.add.image(
                Phaser.Math.Between(-50, GAME_WIDTH),
                Phaser.Math.Between(30, 240),
                'flower_petal'
            ).setDisplaySize(8, 8).setAlpha(Phaser.Math.FloatBetween(0.6, 0.95));

            this.tweens.add({
                targets: petal,
                x: '+=' + Phaser.Math.Between(200, 450),
                y: '+=' + Phaser.Math.Between(80, 200),
                angle: Phaser.Math.Between(180, 720),
                duration: Phaser.Math.Between(4500, 8000),
                repeat: -1,
                delay: Phaser.Math.Between(0, 4000)
            });
            petals.push(petal);
        }
        return petals;
    }

    addWaterRipples(surfaceY, count) {
        count = count || 6;
        var timer = this.time.addEvent({
            delay: 350,
            callback: () => {
                var rx = Phaser.Math.Between(30, GAME_WIDTH - 30);
                var ry = surfaceY + Phaser.Math.Between(-6, 6);
                var ripple = this.add.circle(rx, ry, 3, 0x85C1E9, 0).setStrokeStyle(1.2, 0x85C1E9, 0.8);
                this.tweens.add({
                    targets: ripple,
                    scaleX: 4.5,
                    scaleY: 1.8,
                    alpha: 0,
                    duration: 550,
                    ease: 'Quad.easeOut',
                    onComplete: () => ripple.destroy()
                });
            },
            loop: true
        });
        return timer;
    }

    showSpeechBubble(character, text, offsetX, offsetY) {
        offsetX = offsetX || 0;
        offsetY = offsetY || -75;
        var bubble = new SpeechBubble(this, character.x + offsetX, character.y + offsetY, text, {
            width: 230,
            fontSize: '13.5px'
        });
        bubble.show();
        this.time.delayedCall(3000, () => bubble.hide());
        return bubble;
    }

    addBanderitas(y) {
        y = y || 95;
        var group = [];
        for (var b = 0; b < 6; b++) {
            var flag = this.add.image(b * 160 + 80, y, 'banderitas');
            group.push(flag);
            this.tweens.add({
                targets: flag,
                y: y + 3,
                angle: { from: -1.5, to: 1.5 },
                duration: 1800 + b * 200,
                yoyo: true,
                repeat: -1,
                ease: 'Sine.easeInOut'
            });
        }
        return group;
    }

    addAnimatedJeepney(startX, targetX, y, duration, delay) {
        var container = this.add.container(startX, y);
        var jeep = this.add.image(0, 0, 'jeepney').setDisplaySize(96, 40);
        container.add(jeep);

        // Suspension bounce
        this.tweens.add({
            targets: jeep,
            y: { from: -1.5, to: 1.5 },
            duration: 180,
            yoyo: true,
            repeat: -1,
            ease: 'Sine.easeInOut'
        });

        // Forward drive motion
        this.tweens.add({
            targets: container,
            x: targetX,
            duration: duration || 8000,
            delay: delay || 0,
            ease: 'Linear'
        });

        // Exhaust smoke puffs
        var smokeEvent = this.time.addEvent({
            delay: 350,
            callback: () => {
                if (container.x < -100 || container.x > GAME_WIDTH + 100) return;
                var puff = this.add.circle(container.x - 48, container.y + 12, 3, 0xCCCCCC, 0.7);
                this.tweens.add({
                    targets: puff,
                    x: puff.x - 20,
                    y: puff.y - 10,
                    scale: 2.2,
                    alpha: 0,
                    duration: 600,
                    onComplete: () => puff.destroy()
                });
            },
            loop: true
        });

        return container;
    }

    addChimneySmoke(x, y, count) {
        for (var s = 0; s < (count || 4); s++) {
            var puff = this.add.circle(x, y, 4, 0xEEEEEE, 0.45);
            this.tweens.add({
                targets: puff,
                y: y - 60,
                x: x + Phaser.Math.Between(-15, 25),
                scale: { from: 0.8, to: 2.4 },
                alpha: { from: 0.5, to: 0 },
                duration: Phaser.Math.Between(2400, 3600),
                repeat: -1,
                delay: s * 700,
                ease: 'Sine.easeOut'
            });
        }
    }

    addElectricalSpark(x, y) {
        return this.time.addEvent({
            delay: 450,
            callback: () => {
                for (var s = 0; s < 4; s++) {
                    var ang = Math.random() * Math.PI * 2;
                    var dist = Phaser.Math.Between(8, 22);
                    var spark = this.add.circle(x, y, 2.5, Math.random() > 0.4 ? 0xF1C40F : 0x00FFFF, 0.95);
                    this.tweens.add({
                        targets: spark,
                        x: x + Math.cos(ang) * dist,
                        y: y + Math.sin(ang) * dist,
                        scale: 0,
                        alpha: 0,
                        duration: 180,
                        onComplete: () => spark.destroy()
                    });
                }
            },
            loop: true
        });
    }

    addBirds(count) {
        for (var i = 0; i < (count || 3); i++) {
            var birdGfx = this.add.graphics();
            birdGfx.lineStyle(2, 0x2C3E50, 0.75);
            birdGfx.beginPath();
            birdGfx.arc(-6, 0, 6, Math.PI, 0, false);
            birdGfx.arc(6, 0, 6, Math.PI, 0, false);
            birdGfx.strokePath();
            birdGfx.setPosition(Phaser.Math.Between(-100, 200), Phaser.Math.Between(40, 110));

            this.tweens.add({
                targets: birdGfx,
                x: GAME_WIDTH + 150,
                y: birdGfx.y + Phaser.Math.Between(-20, 20),
                duration: Phaser.Math.Between(12000, 18000),
                repeat: -1,
                delay: i * 2500
            });
        }
    }

    addFlyingDebris(count) {
        for (var d = 0; d < (count || 8); d++) {
            var debris = this.add.image(
                Phaser.Math.Between(-200, GAME_WIDTH / 2),
                Phaser.Math.Between(80, GAME_HEIGHT - 60),
                'yero_debris'
            ).setDisplaySize(28, 14).setAlpha(0.85);

            this.tweens.add({
                targets: debris,
                x: GAME_WIDTH + 200,
                y: debris.y + Phaser.Math.Between(-30, 40),
                angle: Phaser.Math.Between(360, 1080),
                duration: Phaser.Math.Between(700, 1500),
                repeat: -1,
                repeatDelay: Phaser.Math.Between(200, 800),
                delay: Phaser.Math.Between(0, 2000)
            });
        }
    }

    addDetailedCityBackdrop(sceneType) {
        // Multi-layered authentic Philippine town & residential backdrop
        var alphaVal = sceneType === 'blackout' ? 0.45 : (sceneType === 'storm' ? 0.6 : 0.95);
        var tintVal  = sceneType === 'blackout' ? 0x212F3D : (sceneType === 'storm' ? 0x34495E : 0xFFFFFF);

        // Layer 1: Far apartment blocks and tall townhouses (skyline)
        var farBuildings = [
            { x: 70,  y: GAME_HEIGHT - 120, key: 'building_apartment', w: 60, h: 110 },
            { x: 230, y: GAME_HEIGHT - 110, key: 'building_townhouse', w: 50, h: 95 },
            { x: 370, y: GAME_HEIGHT - 115, key: 'building_apartment', w: 58, h: 105 },
            { x: 530, y: GAME_HEIGHT - 110, key: 'building_townhouse', w: 50, h: 95 },
            { x: 730, y: GAME_HEIGHT - 120, key: 'building_apartment', w: 62, h: 112 },
            { x: 890, y: GAME_HEIGHT - 110, key: 'building_townhouse', w: 50, h: 95 }
        ];
        farBuildings.forEach(b => {
            var img = this.add.image(b.x, b.y, b.key).setDisplaySize(b.w, b.h).setAlpha(alphaVal * 0.75);
            if (tintVal !== 0xFFFFFF) img.setTint(tintVal);
        });

        // Layer 2: Mid-ground 2-story houses and suburban residential homes
        var midHouses = [
            { x: 130, y: GAME_HEIGHT - 90, key: 'house_two_story', w: 58, h: 72 },
            { x: 300, y: GAME_HEIGHT - 82, key: 'house_bungalow',  w: 44, h: 48 },
            { x: 450, y: GAME_HEIGHT - 90, key: 'house_two_story', w: 58, h: 72 },
            { x: 630, y: GAME_HEIGHT - 82, key: 'house_bungalow',  w: 44, h: 48 },
            { x: 810, y: GAME_HEIGHT - 90, key: 'house_two_story', w: 58, h: 72 }
        ];
        midHouses.forEach(h => {
            var img = this.add.image(h.x, h.y, h.key).setDisplaySize(h.w, h.h).setAlpha(alphaVal);
            if (tintVal !== 0xFFFFFF) img.setTint(tintVal);
        });
    }

    addBuildingRow(count, key, alphaVal, tint) {
        for (var i = 0; i < count; i++) {
            var h = Phaser.Math.Between(80, 140);
            var b = this.add.image(i * 180 + 90, GAME_HEIGHT - h / 2 - 60, key)
                .setDisplaySize(64, h).setAlpha(alphaVal !== undefined ? alphaVal : 0.7);
            if (tint) b.setTint(tint);
        }
    }

    addClouds(yMin, yMax, count) {
        for (var c = 0; c < (count || 4); c++) {
            var cloud = this.add.ellipse(
                Phaser.Math.Between(-150, GAME_WIDTH),
                Phaser.Math.Between(yMin || 35, yMax || 110),
                Phaser.Math.Between(90, 170), Phaser.Math.Between(28, 48),
                0xFFFFFF, Phaser.Math.FloatBetween(0.55, 0.80)
            );
            this.tweens.add({
                targets: cloud,
                x: GAME_WIDTH + 220,
                duration: Phaser.Math.Between(20000, 36000),
                repeat: -1,
                delay: Phaser.Math.Between(0, 8000)
            });
        }
    }

    addRainLayer(count, speedY, speedX, alphaVal) {
        var group = this.add.group();
        for (var i = 0; i < count; i++) {
            var drop = this.add.image(
                Phaser.Math.Between(0, GAME_WIDTH),
                Phaser.Math.Between(-100, GAME_HEIGHT),
                'raindrop'
            ).setAlpha(alphaVal || 0.6);
            group.add(drop);
        }
        this.time.addEvent({
            delay: 30,
            callback: () => {
                group.children.entries.forEach(drop => {
                    drop.y += speedY || 12;
                    drop.x -= speedX || 2;
                    if (drop.y > GAME_HEIGHT) {
                        drop.y = -10;
                        drop.x = Phaser.Math.Between(0, GAME_WIDTH);
                    }
                });
            },
            loop: true
        });
        return group;
    }
}

// ============================================================
// BOOT SCENE — Generate Pixel Art Assets
// ============================================================
class BootScene extends Phaser.Scene {
    constructor() { super('BootScene'); }

    create() {
        this.generateTextures();
        this.scene.start('Scene1PeacefulMorning');
    }

    generateTextures() {
        // Sky backgrounds
        this._makeGradient('sky_bg', [
            [0, '#64B5F6'], [0.4, '#90CAF9'], [1, '#E3F2FD']
        ]);
        this._makeGradient('storm_bg', [
            [0, '#0d1117'], [0.4, '#1b2332'], [1, '#2d3748']
        ]);

        // Environment backdrops & infrastructure
        this.createMountainTexture();
        this.createElectricPoleTexture();
        this.createRoadTexture();
        this.createBanderitasTexture();
        this.createYeroTexture();
        this.createCommandTentTexture();
        this.createSariSariStoreTexture();
        this.createBahayKuboTexture();
        this.createPalmTreeTexture();
        this.createStreetlampTexture();
        this.createWelcomeArchTexture();
        this.createPanaderiaTexture();
        this.createTricycleTexture();
        this.createBasketballHoopTexture();
        this.createAspinDogTexture();
        this.createEvacSignTexture();
        this.createSirenPoleTexture();
        this.createRescueBoatTexture();
        this.createReliefTableTexture();
        this.createLighthouseTexture();
        this.createCalamansiTreeTexture();
        this.createTanodOutpostTexture();
        this.createBougainvilleaPetalTexture();
        this.createWaterFoamTexture();
        this.createCellTowerTexture();
        this.createWatchTowerTexture();
        this.createTownhouseTexture();
        this.createTwoStoryHouseTexture();
        this.createApartmentBlockTexture();
        this.createBungalowTexture();
        this.createRoosterTexture();

        // Ground tiles
        this.createColoredTexture('ground_tile',     32, 32, '#708090');
        this.createColoredTexture('ground_tile_mud', 32, 32, '#8B4513');

        // Buildings
        this.createColoredTexture('building_1', 64, 120, '#4A4A4A');
        this.createColoredTexture('building_2', 48,  96, '#5D6D7E');
        this.createColoredTexture('building_3', 56,  80, '#7F8C8D');
        this.createColoredTexture('slum_house',  64,  48, '#A0522D');
        this.createColoredTexture('window',      12,  12, '#87CEEB');

        // Characters
        this.createCharacterTexture('villager',       '#3498DB', '#DEB887');
        this.createCharacterTexture('responder',      '#E74C3C', '#DEB887');
        this.createCharacterTexture('elderly',        '#9B59B6', '#DEB887');
        this.createCharacterTexture('tech_volunteer', '#2ECC71', '#DEB887');
        this.createCharacterTexture('child',          '#F39C12', '#DEB887');
        this.createCharacterTexture('vendor',         '#E67E22', '#DEB887');

        // Devices
        this.createResQPlugTexture();
        this.createPhoneTexture();
        this.createSignalTexture();

        // Effects
        this.createColoredTexture('raindrop', 2, 8, '#74B9FF');
        this.createColoredTexture('packet',   8, 8, '#00FF88');

        // Message bubbles
        this.createMessageBubble('sos_msg',    '#E74C3C', 'SOS');
        this.createMessageBubble('evac_msg',   '#F39C12', 'EVAC');
        this.createMessageBubble('status_msg', '#2ECC71', 'OK');

        // Decorations
        this.createTreeTexture();
        this.createJeepneyTexture();

        // Split screen
        this.createColoredTexture('red_overlay',   GAME_WIDTH / 2, GAME_HEIGHT, '#E74C3C');
        this.createColoredTexture('green_overlay',  GAME_WIDTH / 2, GAME_HEIGHT, '#2ECC71');
    }

    _makeGradient(key, stops) {
        var cv  = this.textures.createCanvas(key, GAME_WIDTH, GAME_HEIGHT);
        var ctx = cv.context;
        var g   = ctx.createLinearGradient(0, 0, 0, GAME_HEIGHT);
        stops.forEach(s => g.addColorStop(s[0], s[1]));
        ctx.fillStyle = g;
        ctx.fillRect(0, 0, GAME_WIDTH, GAME_HEIGHT);
        cv.refresh();
    }

    createMountainTexture() {
        var cv  = this.textures.createCanvas('mountain_bg', GAME_WIDTH, 140);
        var ctx = cv.context;

        // Far mountain range (soft silhouette)
        ctx.fillStyle = '#4A6572';
        ctx.beginPath();
        ctx.moveTo(0, 140);
        ctx.lineTo(0, 60);
        ctx.lineTo(120, 20);
        ctx.lineTo(260, 70);
        ctx.lineTo(380, 15);
        ctx.lineTo(520, 65);
        ctx.lineTo(680, 10);
        ctx.lineTo(820, 55);
        ctx.lineTo(960, 30);
        ctx.lineTo(960, 140);
        ctx.closePath();
        ctx.fill();

        // Mid mountain range (darker)
        ctx.fillStyle = '#34495E';
        ctx.beginPath();
        ctx.moveTo(0, 140);
        ctx.lineTo(0, 80);
        ctx.lineTo(180, 45);
        ctx.lineTo(340, 95);
        ctx.lineTo(480, 50);
        ctx.lineTo(620, 90);
        ctx.lineTo(760, 40);
        ctx.lineTo(960, 75);
        ctx.lineTo(960, 140);
        ctx.closePath();
        ctx.fill();

        cv.refresh();
    }

    createElectricPoleTexture() {
        var cv  = this.textures.createCanvas('electric_pole', 32, 120);
        var ctx = cv.context;

        // Main wooden pole with multi-tone grain
        ctx.fillStyle = '#4E342E'; ctx.fillRect(13, 0, 6, 120);
        ctx.fillStyle = '#5D4037'; ctx.fillRect(14, 0, 3, 120); // highlight grain
        ctx.fillStyle = '#3E2723'; ctx.fillRect(17, 0, 2, 120); // shadow edge

        // Top heavy crossbeam with weather wear
        ctx.fillStyle = '#37474F'; ctx.fillRect(2, 12, 28, 5);
        ctx.fillStyle = '#546E7A'; ctx.fillRect(2, 12, 28, 2); // metallic top edge

        // High-voltage insulators (porcelain cups with specular dots)
        [4, 14, 24].forEach(ix => {
            ctx.fillStyle = '#CFD8DC'; ctx.fillRect(ix, 6, 4, 6);
            ctx.fillStyle = '#ECEFF1'; ctx.fillRect(ix, 6, 2, 6);
            ctx.fillStyle = '#FFFFFF'; ctx.fillRect(ix + 1, 7, 2, 2);
        });

        // Transformer box mounted on side with cooling fins
        ctx.fillStyle = '#455A64'; ctx.fillRect(19, 32, 11, 17);
        ctx.fillStyle = '#607D8B'; ctx.fillRect(20, 33, 9, 15);
        // Cooling fin lines
        ctx.fillStyle = '#37474F';
        for (var fy = 35; fy < 46; fy += 3) ctx.fillRect(21, fy, 7, 1);
        ctx.fillStyle = '#F1C40F'; ctx.fillRect(23, 42, 3, 3); // High voltage lightning hazard decal

        // Diagonal metal brace with rivets
        ctx.strokeStyle = '#37474F'; ctx.lineWidth = 1.5;
        ctx.beginPath(); ctx.moveTo(6, 17); ctx.lineTo(13, 26); ctx.stroke();
        ctx.beginPath(); ctx.moveTo(26, 17); ctx.lineTo(19, 26); ctx.stroke();
        ctx.fillStyle = '#B0BEC5'; ctx.fillRect(5, 16, 2, 2); ctx.fillRect(25, 16, 2, 2);

        cv.refresh();
    }

    createRoadTexture() {
        var cv  = this.textures.createCanvas('road_pavement', 64, 32);
        var ctx = cv.context;

        // Dark asphalt body with aggregate texture
        ctx.fillStyle = '#1A252F'; ctx.fillRect(0, 0, 64, 32);

        // Concrete curb with top highlight and shadow bottom
        ctx.fillStyle = '#7F8C8D'; ctx.fillRect(0, 0, 64, 3);
        ctx.fillStyle = '#BDC3C7'; ctx.fillRect(0, 0, 64, 1);

        // Center yellow dashed road paint with worn edges
        ctx.fillStyle = '#F39C12'; ctx.fillRect(12, 14, 40, 4);
        ctx.fillStyle = '#F1C40F'; ctx.fillRect(14, 15, 36, 2);

        // Asphalt aggregate texture specks
        ctx.fillStyle = '#2C3E50';
        ctx.fillRect(4, 7, 3, 2); ctx.fillRect(22, 24, 4, 2); ctx.fillRect(48, 8, 3, 2);
        ctx.fillStyle = '#111827';
        ctx.fillRect(16, 20, 3, 1); ctx.fillRect(38, 9, 4, 1); ctx.fillRect(58, 22, 2, 2);

        cv.refresh();
    }

    createBanderitasTexture() {
        var cv  = this.textures.createCanvas('banderitas', 160, 24);
        var ctx = cv.context;

        // String line with sag
        ctx.strokeStyle = '#2C3E50'; ctx.lineWidth = 1.2;
        ctx.beginPath(); ctx.moveTo(0, 4); ctx.quadraticCurveTo(80, 14, 160, 4); ctx.stroke();

        // Colorful pennant triangles
        var colors = ['#E74C3C', '#F1C40F', '#3498DB', '#2ECC71', '#9B59B6', '#E67E22', '#00FF88'];
        for (var i = 0; i < 7; i++) {
            var px = 10 + i * 21;
            var py = 4 + Math.sin((i / 6) * Math.PI) * 5;
            ctx.fillStyle = colors[i % colors.length];
            ctx.beginPath();
            ctx.moveTo(px, py);
            ctx.lineTo(px + 14, py + 2);
            ctx.lineTo(px + 7, py + 14);
            ctx.closePath();
            ctx.fill();
        }

        cv.refresh();
    }

    createYeroTexture() {
        ['yero', 'yero_debris'].forEach(key => {
            var cv  = this.textures.createCanvas(key, 32, 16);
            var ctx = cv.context;

            // Metallic galvanized sheet with ridges
            ctx.fillStyle = '#BDC3C7'; ctx.fillRect(0, 0, 32, 16);
            ctx.fillStyle = '#95A5A6';
            for (var r = 2; r < 32; r += 4) {
                ctx.fillRect(r, 0, 2, 16);
            }
            // Weathered rust specks & highlights
            ctx.fillStyle = '#7F8C8D'; ctx.fillRect(4, 3, 2, 2); ctx.fillRect(20, 10, 3, 2);
            ctx.strokeStyle = '#5D6D7E'; ctx.lineWidth = 1;
            ctx.strokeRect(0, 0, 32, 16);

            cv.refresh();
        });
    }

    createCommandTentTexture() {
        var cv  = this.textures.createCanvas('command_tent', 96, 60);
        var ctx = cv.context;

        // Tent roof canopy
        ctx.fillStyle = '#E67E22';
        ctx.beginPath();
        ctx.moveTo(48, 8);
        ctx.lineTo(94, 26);
        ctx.lineTo(2, 26);
        ctx.closePath();
        ctx.fill();

        // Canopy highlight
        ctx.fillStyle = '#F39C12';
        ctx.beginPath();
        ctx.moveTo(48, 8);
        ctx.lineTo(70, 26);
        ctx.lineTo(48, 26);
        ctx.closePath();
        ctx.fill();

        // Tent wall body
        ctx.fillStyle = '#D35400'; ctx.fillRect(8, 26, 80, 32);
        ctx.fillStyle = '#1a1a2e'; ctx.fillRect(36, 32, 24, 26); // tent entrance

        // DRRMC sign on canopy
        ctx.fillStyle = '#FFFFFF'; ctx.font = 'bold 8px Courier New'; ctx.textAlign = 'center';
        ctx.fillText('DRRMC HQ', 48, 22);

        // Antenna mast
        ctx.strokeStyle = '#BDC3C7'; ctx.lineWidth = 2;
        ctx.beginPath(); ctx.moveTo(48, 8); ctx.lineTo(48, 0); ctx.stroke();
        ctx.fillStyle = '#E74C3C'; ctx.fillRect(46, 0, 4, 3); // red beacon

        cv.refresh();
    }

    createWelcomeArchTexture() {
        var cv  = this.textures.createCanvas('welcome_arch', 220, 150);
        var ctx = cv.context;

        // Left & Right tall concrete / brick support pillars with weathered stone stippling
        ctx.fillStyle = '#6D4C41'; ctx.fillRect(8, 25, 24, 115);
        ctx.fillStyle = '#795548'; ctx.fillRect(10, 25, 20, 115);
        ctx.fillStyle = '#5D4037'; ctx.fillRect(28, 25, 4, 115); // right shadow
        ctx.fillStyle = '#6D4C41'; ctx.fillRect(188, 25, 24, 115);
        ctx.fillStyle = '#795548'; ctx.fillRect(190, 25, 20, 115);
        ctx.fillStyle = '#4E342E'; ctx.fillRect(208, 25, 4, 115); // right shadow

        // Detailed brick mortar line courses
        ctx.fillStyle = '#4E342E';
        for (var py = 30; py < 135; py += 8) {
            ctx.fillRect(8, py, 24, 1.5);
            ctx.fillRect(188, py, 24, 1.5);
        }

        // Heavy concrete base pedestals with chamfered edges
        ctx.fillStyle = '#3E2723';
        ctx.fillRect(4, 135, 32, 15);
        ctx.fillRect(184, 135, 32, 15);
        ctx.fillStyle = '#8D6E63';
        ctx.fillRect(6, 136, 28, 3);
        ctx.fillRect(186, 136, 28, 3);

        // Top arch span beam connecting both pillars with ornamental brackets
        ctx.fillStyle = '#8D6E63'; ctx.fillRect(8, 22, 204, 16);
        ctx.fillStyle = '#5D4037'; ctx.fillRect(8, 36, 204, 2);

        // Spanish clay tile roof canopy with layered curved tiles
        ctx.fillStyle = '#922B21';
        ctx.beginPath();
        ctx.moveTo(0, 22); ctx.lineTo(110, 2); ctx.lineTo(220, 22); ctx.lineTo(215, 28); ctx.lineTo(5, 28);
        ctx.closePath(); ctx.fill();

        ctx.fillStyle = '#E74C3C';
        ctx.beginPath();
        ctx.moveTo(4, 22); ctx.lineTo(110, 4); ctx.lineTo(216, 22); ctx.lineTo(212, 24); ctx.lineTo(8, 24);
        ctx.closePath(); ctx.fill();

        // Tile ridge highlights
        ctx.fillStyle = '#F1948A';
        for (var tx = 14; tx < 205; tx += 12) {
            ctx.fillRect(tx, 16, 2, 8);
        }

        // Golden baroque sign plaque with town crest
        ctx.fillStyle = '#F39C12'; ctx.fillRect(45, 11, 130, 20);
        ctx.fillStyle = '#F1C40F'; ctx.fillRect(47, 13, 126, 16);
        ctx.strokeStyle = '#B9770E'; ctx.lineWidth = 1.5; ctx.strokeRect(45, 11, 130, 20);

        ctx.fillStyle = '#1A1A2E'; ctx.font = "bold 10px 'Press Start 2P', monospace"; ctx.textAlign = 'center';
        ctx.fillText('BARANGAY', 110, 24);

        // Town seal gold medal in center
        ctx.fillStyle = '#F39C12'; ctx.beginPath(); ctx.arc(110, 8, 7, 0, Math.PI * 2); ctx.fill();
        ctx.fillStyle = '#F1C40F'; ctx.beginPath(); ctx.arc(110, 8, 5, 0, Math.PI * 2); ctx.fill();

        // Decorative fiesta mini flags under arch span with multi-color tassels
        var flagColors = ['#E74C3C', '#3498DB', '#F1C40F', '#2ECC71', '#9B59B6'];
        for (var f = 0; f < 11; f++) {
            ctx.fillStyle = flagColors[f % flagColors.length];
            ctx.beginPath();
            ctx.moveTo(40 + f * 13, 38);
            ctx.lineTo(50 + f * 13, 38);
            ctx.lineTo(45 + f * 13, 47);
            ctx.closePath(); ctx.fill();
        }

        cv.refresh();
    }

    createPanaderiaTexture() {
        var cv  = this.textures.createCanvas('panaderia', 84, 75);
        var ctx = cv.context;

        // Brick and wooden plank shop walls
        ctx.fillStyle = '#8D6E63'; ctx.fillRect(2, 20, 80, 55);
        ctx.fillStyle = '#A1887F';
        for (var y = 24; y < 75; y += 7) ctx.fillRect(2, y, 80, 2);

        // Corrugated Galvanized Iron (Yero) canopy roof with ribbed shadows
        ctx.fillStyle = '#7F8C8D';
        ctx.beginPath(); ctx.moveTo(0, 20); ctx.lineTo(42, 4); ctx.lineTo(84, 20); ctx.closePath(); ctx.fill();
        
        // Alternating corrugated zinc rib highlights and rusted edges
        for (var rx = 6; rx < 80; rx += 6) {
            ctx.strokeStyle = '#BDC3C7'; ctx.lineWidth = 1.5;
            ctx.beginPath(); ctx.moveTo(rx, 20); ctx.lineTo(42 + (rx - 42) * 0.4, 6); ctx.stroke();
            ctx.strokeStyle = '#566573'; ctx.lineWidth = 1;
            ctx.beginPath(); ctx.moveTo(rx + 2, 20); ctx.lineTo(42 + (rx - 40) * 0.4, 7); ctx.stroke();
        }
        // Rust patina spots on roof
        ctx.fillStyle = '#A04000';
        ctx.fillRect(10, 17, 6, 2); ctx.fillRect(58, 16, 8, 2); ctx.fillRect(38, 8, 5, 2);

        // Traditional hand-painted Wooden Signboard
        ctx.fillStyle = '#D35400'; ctx.fillRect(10, 22, 64, 14);
        ctx.fillStyle = '#E67E22'; ctx.fillRect(12, 24, 60, 10);
        ctx.strokeStyle = '#7E5109'; ctx.lineWidth = 1; ctx.strokeRect(10, 22, 64, 14);
        ctx.fillStyle = '#FFFFFF'; ctx.font = "bold 8px 'Press Start 2P', monospace"; ctx.textAlign = 'center';
        ctx.fillText('PANADERIA', 42, 32);

        // Storefront window with warm illuminated brick oven glow
        ctx.fillStyle = '#FFF8E1'; ctx.fillRect(10, 38, 42, 28);
        ctx.fillStyle = '#FFE082'; ctx.fillRect(12, 40, 38, 24);
        // Window mullions
        ctx.fillStyle = '#795548'; ctx.fillRect(30, 38, 2, 28); ctx.fillRect(10, 52, 42, 2);

        // Wooden counter ledge
        ctx.fillStyle = '#5D4037'; ctx.fillRect(8, 62, 46, 5);
        ctx.fillStyle = '#8D6E63'; ctx.fillRect(9, 62, 44, 2);

        // Trays of freshly baked golden-brown Pandesal rolls
        ctx.fillStyle = '#D35400';
        for (var p = 0; p < 4; p++) {
            ctx.beginPath(); ctx.arc(16 + p * 8, 48, 3.5, 0, Math.PI * 2); ctx.fill();
            ctx.fillStyle = '#F39C12';
            ctx.beginPath(); ctx.arc(16 + p * 8 - 1, 47, 1.5, 0, Math.PI * 2); ctx.fill();
            ctx.fillStyle = '#D35400';
            ctx.beginPath(); ctx.arc(16 + p * 8, 57, 3.5, 0, Math.PI * 2); ctx.fill();
            ctx.fillStyle = '#F39C12';
            ctx.beginPath(); ctx.arc(16 + p * 8 - 1, 56, 1.5, 0, Math.PI * 2); ctx.fill();
            ctx.fillStyle = '#D35400';
        }

        // Wooden panel door with brass handle
        ctx.fillStyle = '#4E342E'; ctx.fillRect(58, 38, 20, 37);
        ctx.fillStyle = '#6D4C41'; ctx.fillRect(60, 40, 16, 16); ctx.fillRect(60, 58, 16, 15);
        ctx.fillStyle = '#F1C40F'; ctx.fillRect(60, 55, 3, 3); // brass knob

        cv.refresh();
    }

    createTricycleTexture() {
        var cv  = this.textures.createCanvas('tricycle', 64, 38);
        var ctx = cv.context;

        // Sidecar passenger cabin with vibrant Filipino multi-tone paint
        ctx.fillStyle = '#922B21'; ctx.fillRect(0, 8, 38, 20);
        ctx.fillStyle = '#C0392B'; ctx.fillRect(2, 10, 34, 16);
        ctx.fillStyle = '#E74C3C'; ctx.fillRect(4, 12, 30, 8); // top highlight
        ctx.fillStyle = '#F1C40F'; ctx.fillRect(4, 20, 30, 3); // decorative yellow pinstripe

        // Sidecar stainless steel roof with rolled edge
        ctx.fillStyle = '#BDC3C7'; ctx.fillRect(0, 0, 38, 8);
        ctx.fillStyle = '#ECF0F1'; ctx.fillRect(0, 1, 38, 2); // metallic shine
        ctx.fillStyle = '#7F8C8D'; ctx.fillRect(0, 6, 38, 2);

        // Sidecar front windshield with diagonal glass reflection
        ctx.fillStyle = '#85C1E9'; ctx.fillRect(28, 8, 8, 10);
        ctx.fillStyle = '#EBF5FB'; ctx.fillRect(30, 9, 2, 8); // glass gleam
        ctx.strokeStyle = '#2C3E50'; ctx.lineWidth = 1; ctx.strokeRect(28, 8, 8, 10);

        // Motorcycle chassis (black steel engine & frame)
        ctx.fillStyle = '#111827'; ctx.fillRect(38, 12, 22, 14);
        ctx.fillStyle = '#2C3E50'; ctx.fillRect(40, 8, 14, 5); // metallic blue gas tank
        ctx.fillStyle = '#BDC3C7'; ctx.fillRect(42, 9, 10, 1);  // tank chrome trim
        ctx.fillStyle = '#95A5A6'; ctx.fillRect(52, 2, 4, 12);  // front steering fork
        ctx.fillStyle = '#F1C40F'; ctx.fillRect(58, 6, 4, 4);   // amber headlight
        ctx.fillStyle = '#FFFFFF'; ctx.fillRect(59, 7, 2, 2);   // bulb center

        // Heavy-duty knobby rubber tires with chrome spokes
        [8, 28, 54].forEach(cx => {
            // Tire rubber
            ctx.fillStyle = '#111827';
            ctx.beginPath(); ctx.arc(cx, 30, 6.5, 0, Math.PI * 2); ctx.fill();
            // Wheel rim
            ctx.fillStyle = '#BDC3C7';
            ctx.beginPath(); ctx.arc(cx, 30, 3.5, 0, Math.PI * 2); ctx.fill();
            // Axle hub
            ctx.fillStyle = '#37474F';
            ctx.beginPath(); ctx.arc(cx, 30, 1.5, 0, Math.PI * 2); ctx.fill();
            // Tire tread notch
            ctx.fillStyle = '#37474F';
            ctx.fillRect(cx - 6, 29, 2, 2); ctx.fillRect(cx + 4, 29, 2, 2);
        });

        cv.refresh();
    }

    createBasketballHoopTexture() {
        var cv  = this.textures.createCanvas('basketball_hoop', 32, 70);
        var ctx = cv.context;

        // Wooden pole
        ctx.fillStyle = '#5D4037'; ctx.fillRect(4, 10, 4, 60);

        // White backboard with red inner square
        ctx.fillStyle = '#FFFFFF'; ctx.fillRect(8, 0, 22, 18);
        ctx.strokeStyle = '#2C3E50'; ctx.lineWidth = 1; ctx.strokeRect(8, 0, 22, 18);
        ctx.fillStyle = '#E74C3C'; ctx.strokeRect(13, 5, 12, 9);

        // Orange rim
        ctx.fillStyle = '#E67E22'; ctx.fillRect(15, 14, 10, 3);

        // White net
        ctx.strokeStyle = '#BDC3C7'; ctx.lineWidth = 1;
        ctx.beginPath();
        ctx.moveTo(15, 17); ctx.lineTo(18, 25); ctx.lineTo(21, 17); ctx.lineTo(24, 25);
        ctx.stroke();

        cv.refresh();
    }

    createAspinDogTexture() {
        var cv  = this.textures.createCanvas('aspin_dog', 22, 14);
        var ctx = cv.context;

        // Curled tan dog body
        ctx.fillStyle = '#C68A4C';
        ctx.beginPath(); ctx.arc(11, 8, 6, 0, Math.PI * 2); ctx.fill();

        // Head & snout
        ctx.beginPath(); ctx.arc(6, 6, 4, 0, Math.PI * 2); ctx.fill();
        ctx.fillStyle = '#8B5A2B'; ctx.fillRect(2, 6, 3, 3); // snout
        ctx.fillStyle = '#000000'; ctx.fillRect(2, 6, 1.5, 1.5); // nose

        // Ear & tail
        ctx.fillStyle = '#8B5A2B'; ctx.fillRect(6, 3, 3, 3);
        ctx.fillStyle = '#C68A4C';
        ctx.beginPath(); ctx.arc(17, 9, 2.5, 0, Math.PI * 2); ctx.fill();

        cv.refresh();
    }

    createEvacSignTexture() {
        var cv  = this.textures.createCanvas('evac_sign', 48, 40);
        var ctx = cv.context;

        // Metal sign pole
        ctx.fillStyle = '#7F8C8D'; ctx.fillRect(22, 16, 4, 24);

        // Reflective yellow evacuation signboard
        ctx.fillStyle = '#F1C40F'; ctx.fillRect(0, 0, 48, 18);
        ctx.strokeStyle = '#000000'; ctx.lineWidth = 1.5; ctx.strokeRect(0, 0, 48, 18);

        ctx.fillStyle = '#000000'; ctx.font = 'bold 7px monospace'; ctx.textAlign = 'center';
        ctx.fillText('EVAC >>>', 24, 12);

        cv.refresh();
    }

    createSirenPoleTexture() {
        var cv  = this.textures.createCanvas('siren_pole', 24, 80);
        var ctx = cv.context;

        // Steel mast
        ctx.fillStyle = '#566573'; ctx.fillRect(10, 10, 4, 70);

        // Dual conical megaphones
        ctx.fillStyle = '#7F8C8D';
        ctx.beginPath(); ctx.moveTo(10, 16); ctx.lineTo(0, 10); ctx.lineTo(0, 22); ctx.closePath(); ctx.fill();
        ctx.beginPath(); ctx.moveTo(14, 16); ctx.lineTo(24, 10); ctx.lineTo(24, 22); ctx.closePath(); ctx.fill();

        // Top strobe beacon mount
        ctx.fillStyle = '#2C3E50'; ctx.fillRect(8, 4, 8, 6);
        ctx.fillStyle = '#F39C12'; ctx.fillRect(9, 0, 6, 4); // orange strobe

        cv.refresh();
    }

    createRescueBoatTexture() {
        var cv  = this.textures.createCanvas('rescue_boat', 84, 32);
        var ctx = cv.context;

        // Inflatable heavy-duty orange rubber boat pontoon with 3D cylindrical shading
        ctx.fillStyle = '#BA4A00'; // dark bottom shadow
        ctx.beginPath();
        ctx.moveTo(8, 20); ctx.lineTo(76, 20); ctx.lineTo(84, 12); ctx.lineTo(76, 6); ctx.lineTo(8, 6); ctx.lineTo(0, 13);
        ctx.closePath(); ctx.fill();

        ctx.fillStyle = '#E67E22'; // main orange body
        ctx.beginPath();
        ctx.moveTo(8, 18); ctx.lineTo(76, 18); ctx.lineTo(82, 11); ctx.lineTo(76, 7); ctx.lineTo(8, 7); ctx.lineTo(2, 12);
        ctx.closePath(); ctx.fill();

        ctx.fillStyle = '#F39C12'; // top tubular highlight ridge
        ctx.beginPath();
        ctx.moveTo(10, 8); ctx.lineTo(74, 8); ctx.lineTo(76, 10); ctx.lineTo(8, 10);
        ctx.closePath(); ctx.fill();

        // Reinforced textured ribbed bottom floor
        ctx.fillStyle = '#1A252F'; ctx.fillRect(8, 16, 68, 12);
        ctx.fillStyle = '#2C3E50';
        for (var fx = 12; fx < 74; fx += 5) ctx.fillRect(fx, 17, 3, 10); // non-slip floor ribs

        // White perimeter safety lifeline ropes with tied grommet loops
        ctx.strokeStyle = '#FDFEFE'; ctx.lineWidth = 1.5;
        ctx.strokeRect(10, 9, 64, 4);
        ctx.fillStyle = '#BDC3C7';
        [12, 28, 44, 60, 72].forEach(gx => {
            ctx.fillRect(gx - 1, 8, 3, 6); // tie grommets
        });

        // DRRMC rescue badge on hull
        ctx.fillStyle = '#FFFFFF'; ctx.font = "bold 7px 'Share Tech Mono', monospace"; ctx.textAlign = 'center';
        ctx.fillText('DRRMC RESCUE', 42, 23);

        // Heavy-duty outboard motor on stern
        ctx.fillStyle = '#111827'; ctx.fillRect(0, 4, 8, 22);
        ctx.fillStyle = '#455A64'; ctx.fillRect(1, 6, 6, 10); // motor cowl
        ctx.fillStyle = '#90A4AE'; ctx.fillRect(2, 22, 6, 6);  // shaft
        ctx.fillStyle = '#CFD8DC'; ctx.fillRect(0, 26, 4, 3);  // propeller blade

        cv.refresh();
    }

    createReliefTableTexture() {
        var cv  = this.textures.createCanvas('relief_table', 72, 40);
        var ctx = cv.context;

        // Blue table
        ctx.fillStyle = '#2980B9'; ctx.fillRect(4, 18, 64, 6);
        ctx.fillStyle = '#1C2833';
        ctx.fillRect(8, 24, 4, 16); ctx.fillRect(60, 24, 4, 16);

        // Rice sacks & relief boxes
        ctx.fillStyle = '#F5EEF8'; ctx.fillRect(8, 6, 16, 12); // rice sack
        ctx.fillStyle = '#D35400'; ctx.fillRect(28, 4, 18, 14); // carton relief box
        ctx.fillStyle = '#FFFFFF'; ctx.font = 'bold 5px monospace'; ctx.textAlign = 'center';
        ctx.fillText('AID', 37, 13);

        // Bottled water pack
        ctx.fillStyle = '#5DADE2'; ctx.fillRect(50, 8, 16, 10);

        cv.refresh();
    }

    createLighthouseTexture() {
        var cv  = this.textures.createCanvas('lighthouse', 32, 70);
        var ctx = cv.context;

        // Tapered tower with red and white horizontal stripes
        ctx.fillStyle = '#FFFFFF';
        ctx.beginPath(); ctx.moveTo(8, 20); ctx.lineTo(24, 20); ctx.lineTo(28, 70); ctx.lineTo(4, 70); ctx.closePath(); ctx.fill();

        ctx.fillStyle = '#E74C3C';
        ctx.fillRect(6, 30, 20, 10);
        ctx.fillRect(5, 50, 22, 10);

        // Glass lantern room top
        ctx.fillStyle = '#2C3E50'; ctx.fillRect(6, 10, 20, 10);
        ctx.fillStyle = '#F1C40F'; ctx.fillRect(8, 12, 16, 6); // glowing light
        ctx.fillStyle = '#E74C3C'; ctx.beginPath(); ctx.moveTo(6, 10); ctx.lineTo(16, 2); ctx.lineTo(26, 10); ctx.closePath(); ctx.fill();

        cv.refresh();
    }

    createCalamansiTreeTexture() {
        var cv  = this.textures.createCanvas('calamansi_tree', 36, 52);
        var ctx = cv.context;

        // Tree trunk & roots
        ctx.fillStyle = '#6D4C41'; ctx.fillRect(15, 26, 6, 26);
        ctx.fillStyle = '#5D4037'; ctx.fillRect(13, 46, 10, 6);

        // Foliage layers (deep & bright green)
        ctx.fillStyle = '#1E8449';
        ctx.beginPath(); ctx.arc(18, 18, 16, 0, Math.PI * 2); ctx.fill();
        ctx.fillStyle = '#27AE60';
        ctx.beginPath(); ctx.arc(18, 14, 13, 0, Math.PI * 2); ctx.fill();
        ctx.fillStyle = '#2ECC71';
        ctx.beginPath(); ctx.arc(15, 10, 9, 0, Math.PI * 2); ctx.fill();

        // Hanging Calamansi & Mango fruits (yellow and lime green dots)
        var fruits = [
            { x: 8, y: 16, c: '#F1C40F' }, { x: 26, y: 14, c: '#F1C40F' },
            { x: 14, y: 22, c: '#A2D9CE' }, { x: 22, y: 24, c: '#F1C40F' },
            { x: 18, y: 8,  c: '#A2D9CE' }, { x: 28, y: 20, c: '#F1C40F' }
        ];
        fruits.forEach(f => {
            ctx.fillStyle = f.c;
            ctx.beginPath(); ctx.arc(f.x, f.y, 2.5, 0, Math.PI * 2); ctx.fill();
            ctx.fillStyle = '#145A32'; ctx.fillRect(f.x - 0.5, f.y - 3, 1, 1.5); // stem
        });

        cv.refresh();
    }

    createTanodOutpostTexture() {
        var cv  = this.textures.createCanvas('tanod_outpost', 72, 60);
        var ctx = cv.context;

        // Wooden corner posts
        ctx.fillStyle = '#6D4C41';
        ctx.fillRect(4, 18, 5, 42);
        ctx.fillRect(63, 18, 5, 42);

        // Blue galvanized tin roof
        ctx.fillStyle = '#2980B9';
        ctx.beginPath(); ctx.moveTo(0, 18); ctx.lineTo(36, 2); ctx.lineTo(72, 18); ctx.closePath(); ctx.fill();
        ctx.fillStyle = '#3498DB';
        ctx.beginPath(); ctx.moveTo(4, 18); ctx.lineTo(36, 4); ctx.lineTo(68, 18); ctx.closePath(); ctx.fill();

        // Wooden bench & railing
        ctx.fillStyle = '#8D6E63'; ctx.fillRect(6, 42, 60, 6); // bench
        ctx.fillStyle = '#5D4037'; ctx.fillRect(6, 48, 60, 2); // rail

        // Community Notice Board
        ctx.fillStyle = '#F4D03F'; ctx.fillRect(18, 20, 36, 18);
        ctx.strokeStyle = '#7D6608'; ctx.lineWidth = 1; ctx.strokeRect(18, 20, 36, 18);
        ctx.fillStyle = '#1a1a2e'; ctx.font = 'bold 5px Courier New'; ctx.textAlign = 'center';
        ctx.fillText('OUTPOST', 36, 28);
        ctx.fillStyle = '#C0392B'; ctx.fillRect(22, 31, 28, 2); // bulletin note

        cv.refresh();
    }

    createBougainvilleaPetalTexture() {
        var cv  = this.textures.createCanvas('flower_petal', 8, 8);
        var ctx = cv.context;

        ctx.fillStyle = '#E91E63';
        ctx.beginPath();
        ctx.ellipse(4, 4, 3.5, 2, Math.PI / 4, 0, Math.PI * 2);
        ctx.fill();
        ctx.fillStyle = '#F06292';
        ctx.beginPath();
        ctx.ellipse(4, 3, 2, 1, Math.PI / 4, 0, Math.PI * 2);
        ctx.fill();

        cv.refresh();
    }

    createRoosterTexture() {
        var cv  = this.textures.createCanvas('rooster', 14, 14);
        var ctx = cv.context;
        // Body (rich golden-brown / copper)
        ctx.fillStyle = '#D35400'; ctx.fillRect(3, 4, 7, 6);
        ctx.fillStyle = '#BA4A00'; ctx.fillRect(4, 5, 5, 4);
        // Head & Beak
        ctx.fillStyle = '#E67E22'; ctx.fillRect(7, 2, 4, 4);
        ctx.fillStyle = '#F1C40F'; ctx.fillRect(11, 3, 3, 2);
        // Red Comb & Wattle
        ctx.fillStyle = '#E74C3C'; ctx.fillRect(8, 0, 3, 2);
        ctx.fillStyle = '#E74C3C'; ctx.fillRect(10, 5, 2, 2);
        // Eye
        ctx.fillStyle = '#1A1A2E'; ctx.fillRect(9, 3, 1, 1);
        // Iridescent emerald green tail feathers
        ctx.fillStyle = '#1E8449'; ctx.fillRect(0, 2, 4, 3);
        ctx.fillStyle = '#145A32'; ctx.fillRect(1, 1, 2, 3);
        // Yellow legs & feet
        ctx.fillStyle = '#F39C12';
        ctx.fillRect(4, 10, 1, 4); ctx.fillRect(7, 10, 1, 4);
        ctx.fillRect(3, 13, 3, 1); ctx.fillRect(6, 13, 3, 1);
        cv.refresh();
    }

    createWaterFoamTexture() {
        var cv  = this.textures.createCanvas('water_foam', 48, 8);
        var ctx = cv.context;

        ctx.fillStyle = '#EBF5FB';
        ctx.beginPath();
        for (var i = 0; i < 48; i += 8) {
            ctx.arc(i + 4, 4, 3.5, 0, Math.PI * 2);
        }
        ctx.fill();
        ctx.fillStyle = '#AED6F1';
        for (var i = 0; i < 48; i += 6) {
            ctx.fillRect(i, 5, 4, 2);
        }

        cv.refresh();
    }

    createCellTowerTexture() {
        var cv  = this.textures.createCanvas('cell_tower', 40, 160);
        var ctx = cv.context;

        // Base transformer box & concrete footings
        ctx.fillStyle = '#4A4A4A'; ctx.fillRect(4, 142, 32, 18);
        ctx.fillStyle = '#F1C40F'; ctx.fillRect(16, 148, 8, 8); // warning sign
        ctx.fillStyle = '#000000'; ctx.font = 'bold 6px monospace'; ctx.fillText('⚡', 18, 154);

        // Tapered main lattice steel legs (red and white safety bands)
        var bands = [
            { y1: 142, y2: 110, c: '#C0392B' },
            { y1: 110, y2: 80,  c: '#ECF0F1' },
            { y1: 80,  y2: 50,  c: '#C0392B' },
            { y1: 50,  y2: 20,  c: '#ECF0F1' },
            { y1: 20,  y2: 8,   c: '#C0392B' }
        ];

        bands.forEach(b => {
            ctx.strokeStyle = b.c;
            ctx.lineWidth = 2;
            var w1 = 4 + (b.y1 / 160) * 14;
            var w2 = 4 + (b.y2 / 160) * 14;
            ctx.beginPath();
            ctx.moveTo(20 - w1, b.y1); ctx.lineTo(20 - w2, b.y2);
            ctx.moveTo(20 + w1, b.y1); ctx.lineTo(20 + w2, b.y2);
            ctx.stroke();
        });

        // Steel cross-brace diagonals
        ctx.strokeStyle = '#7F8C8D';
        ctx.lineWidth = 1;
        for (var y = 140; y >= 20; y -= 15) {
            var w_bot = 4 + (y / 160) * 14;
            var w_top = 4 + ((y - 15) / 160) * 14;
            ctx.beginPath();
            ctx.moveTo(20 - w_bot, y); ctx.lineTo(20 + w_top, y - 15);
            ctx.moveTo(20 + w_bot, y); ctx.lineTo(20 - w_top, y - 15);
            ctx.moveTo(20 - w_bot, y); ctx.lineTo(20 + w_bot, y); // horizontal strut
            ctx.stroke();
        }

        // Cellular Sector Antenna Panels (white bars)
        ctx.fillStyle = '#FFFFFF';
        ctx.fillRect(10, 22, 4, 18);
        ctx.fillRect(26, 22, 4, 18);
        ctx.fillRect(18, 38, 4, 16);

        // Microwave Drum Dish (circular antenna)
        ctx.fillStyle = '#BDC3C7';
        ctx.beginPath(); ctx.arc(20, 65, 7, 0, Math.PI * 2); ctx.fill();
        ctx.fillStyle = '#7F8C8D';
        ctx.beginPath(); ctx.arc(20, 65, 4, 0, Math.PI * 2); ctx.fill();

        // Aviation Red Warning Beacon on top mast
        ctx.fillStyle = '#FFFFFF'; ctx.fillRect(19, 4, 2, 8); // antenna mast
        ctx.fillStyle = '#E74C3C';
        ctx.beginPath(); ctx.arc(20, 4, 3, 0, Math.PI * 2); ctx.fill();

        cv.refresh();
    }

    createWatchTowerTexture() {
        var cv  = this.textures.createCanvas('watch_tower', 48, 96);
        var ctx = cv.context;

        // Timber / steel stilt framework legs
        ctx.fillStyle = '#5D4037';
        ctx.fillRect(8, 36, 4, 60);
        ctx.fillRect(36, 36, 4, 60);

        // Cross-bracing on tower legs
        ctx.strokeStyle = '#8D6E63';
        ctx.lineWidth = 1.5;
        for (var py = 40; py < 90; py += 16) {
            ctx.beginPath();
            ctx.moveTo(8, py); ctx.lineTo(40, py + 16);
            ctx.moveTo(40, py); ctx.lineTo(8, py + 16);
            ctx.moveTo(8, py); ctx.lineTo(40, py);
            ctx.stroke();
        }

        // Observation Lookout Platform & Deck
        ctx.fillStyle = '#4E342E'; ctx.fillRect(4, 32, 40, 6);
        ctx.fillStyle = '#2980B9'; ctx.fillRect(10, 18, 28, 14); // enclosed relay cabin
        ctx.fillStyle = '#F39C12'; ctx.fillRect(14, 22, 8, 6);   // warm window light

        // Safety railing
        ctx.strokeStyle = '#D7CCC8'; ctx.lineWidth = 1;
        ctx.strokeRect(4, 26, 40, 6);

        // Tilted Photovoltaic Solar Panel Array on side of deck
        ctx.fillStyle = '#1B4F72';
        ctx.beginPath();
        ctx.moveTo(2, 28); ctx.lineTo(12, 18); ctx.lineTo(12, 26); ctx.lineTo(2, 36);
        ctx.closePath(); ctx.fill();
        ctx.strokeStyle = '#5DADE2'; ctx.lineWidth = 0.8;
        ctx.stroke();

        // High-Gain Fiberglass LoRa Antenna Mast (433MHz)
        ctx.fillStyle = '#E2E8F0'; ctx.fillRect(23, 2, 3, 16);
        ctx.fillStyle = '#2ECC71';
        ctx.beginPath(); ctx.arc(24.5, 2, 3, 0, Math.PI * 2); ctx.fill(); // glowing green active LED

        // Directional Sector Antenna Yagi Prongs
        ctx.fillStyle = '#94A3B8';
        ctx.fillRect(20, 6, 9, 1);
        ctx.fillRect(21, 9, 7, 1);
        ctx.fillRect(22, 12, 5, 1);

        cv.refresh();
    }

    createTownhouseTexture() {
        var cv  = this.textures.createCanvas('building_townhouse', 56, 110);
        var ctx = cv.context;

        // Concrete / stucco facade body
        ctx.fillStyle = '#D5D8DC'; ctx.fillRect(2, 14, 52, 96);
        ctx.fillStyle = '#ABB2B9'; ctx.fillRect(2, 14, 3, 96);

        // Floor division mouldings
        ctx.fillStyle = '#7F8C8D';
        ctx.fillRect(2, 45, 52, 3);
        ctx.fillRect(2, 78, 52, 3);

        // Ground Floor: Roll-up steel shutter garage / door
        ctx.fillStyle = '#5D6D7E'; ctx.fillRect(8, 83, 40, 27);
        ctx.fillStyle = '#34495E';
        for (var sy = 86; sy < 108; sy += 4) {
            ctx.fillRect(8, sy, 40, 1);
        }

        // Floors 2 & 3: Multi-pane windows with glass & white frames
        var windowPositions = [
            { x: 8, y: 22 }, { x: 32, y: 22 },
            { x: 8, y: 53 }, { x: 32, y: 53 }
        ];
        windowPositions.forEach(w => {
            ctx.fillStyle = '#FFFFFF'; ctx.fillRect(w.x, w.y, 16, 18);
            ctx.fillStyle = '#85C1E9'; ctx.fillRect(w.x + 1, w.y + 1, 14, 16);
            // Window pane grid
            ctx.fillStyle = '#FFFFFF';
            ctx.fillRect(w.x + 7, w.y + 1, 2, 16);
            ctx.fillRect(w.x + 1, w.y + 8, 14, 2);
            // Window sill
            ctx.fillStyle = '#7F8C8D'; ctx.fillRect(w.x - 1, w.y + 19, 18, 2);
        });

        // Air conditioning condenser unit on Floor 2
        ctx.fillStyle = '#E5E8E8'; ctx.fillRect(49, 58, 6, 8);
        ctx.fillStyle = '#7F8C8D'; ctx.fillRect(50, 60, 4, 4);

        // Rooftop Balustrade & Stainless Steel Water Tank (Tangke)
        ctx.fillStyle = '#95A5A6'; ctx.fillRect(0, 10, 56, 4); // parapet
        // Water tank legs
        ctx.fillStyle = '#2C3E50';
        ctx.fillRect(36, 4, 2, 8); ctx.fillRect(48, 4, 2, 8);
        // Cylindrical tank body
        ctx.fillStyle = '#BDC3C7'; ctx.fillRect(34, 0, 18, 6);
        ctx.fillStyle = '#ECF0F1'; ctx.fillRect(34, 1, 18, 2);

        cv.refresh();
    }

    createTwoStoryHouseTexture() {
        var cv  = this.textures.createCanvas('house_two_story', 64, 80);
        var ctx = cv.context;

        // Ground floor: painted concrete
        ctx.fillStyle = '#AEB6BF'; ctx.fillRect(4, 38, 56, 42);
        ctx.fillStyle = '#85929E'; ctx.fillRect(4, 38, 2, 42);

        // Mahogany front door
        ctx.fillStyle = '#6E2C00'; ctx.fillRect(8, 48, 16, 32);
        ctx.fillStyle = '#F1C40F'; ctx.fillRect(20, 64, 2, 2); // brass doorknob

        // Ground floor window with security iron grills
        ctx.fillStyle = '#FFFFFF'; ctx.fillRect(32, 50, 24, 18);
        ctx.fillStyle = '#AED6F1'; ctx.fillRect(33, 51, 22, 16);
        ctx.fillStyle = '#1C2833';
        for (var gx = 36; gx <= 52; gx += 4) {
            ctx.fillRect(gx, 51, 1, 16);
        }

        // Second floor: Philippine varnished wood siding
        ctx.fillStyle = '#795548'; ctx.fillRect(2, 16, 60, 24);
        ctx.fillStyle = '#5D4037';
        for (var wy = 18; wy < 40; wy += 4) {
            ctx.fillRect(2, wy, 60, 1);
        }

        // Second floor sliding jalousie windows
        ctx.fillStyle = '#FFFFFF'; ctx.fillRect(6, 19, 22, 16);
        ctx.fillStyle = '#D6EAF8'; ctx.fillRect(7, 20, 20, 14);
        ctx.fillStyle = '#FFFFFF'; ctx.fillRect(34, 19, 24, 16);
        ctx.fillStyle = '#D6EAF8'; ctx.fillRect(35, 20, 22, 14);

        // Balcony railing with iron floral detail
        ctx.strokeStyle = '#2C3E50'; ctx.lineWidth = 1;
        ctx.strokeRect(32, 28, 28, 9);
        ctx.fillStyle = '#27AE60'; ctx.fillRect(34, 26, 4, 3); // potted plant

        // Pitched roof (Spanish clay tile)
        ctx.fillStyle = '#C0392B';
        ctx.beginPath();
        ctx.moveTo(0, 16); ctx.lineTo(32, 0); ctx.lineTo(64, 16);
        ctx.closePath(); ctx.fill();
        ctx.fillStyle = '#E74C3C';
        ctx.beginPath();
        ctx.moveTo(2, 15); ctx.lineTo(32, 2); ctx.lineTo(62, 15);
        ctx.closePath(); ctx.fill();

        cv.refresh();
    }

    createApartmentBlockTexture() {
        var cv  = this.textures.createCanvas('building_apartment', 72, 130);
        var ctx = cv.context;

        // Concrete multi-tier structure
        ctx.fillStyle = '#7F8C8D'; ctx.fillRect(2, 16, 68, 114);
        ctx.fillStyle = '#566573'; ctx.fillRect(2, 16, 3, 114);

        // Floor division lines
        for (var f = 45; f < 130; f += 28) {
            ctx.fillStyle = '#34495E'; ctx.fillRect(2, f, 68, 3);
        }

        // Window grid across floors
        for (var r = 0; r < 4; r++) {
            var wy = 22 + r * 28;
            for (var c = 0; c < 3; c++) {
                var wx = 8 + c * 18;
                ctx.fillStyle = '#FFFFFF'; ctx.fillRect(wx, wy, 12, 15);
                ctx.fillStyle = (r === 1 && c === 1) ? '#F9E79F' : '#85C1E9';
                ctx.fillRect(wx + 1, wy + 1, 10, 13);
                // Window cross frame
                ctx.fillStyle = '#FFFFFF';
                ctx.fillRect(wx + 5, wy + 1, 2, 13);
                ctx.fillRect(wx + 1, wy + 6, 10, 2);
            }
        }

        // Steel Fire Escape Ladder on right side
        ctx.fillStyle = '#1C2833';
        ctx.fillRect(64, 20, 2, 105); ctx.fillRect(68, 20, 2, 105);
        for (var ly = 24; ly < 125; ly += 6) {
            ctx.fillRect(64, ly, 6, 1.5);
        }

        // Rooftop Parapet Wall & TV Antenna Mast
        ctx.fillStyle = '#566573'; ctx.fillRect(0, 12, 72, 5);
        // Metal antenna
        ctx.fillStyle = '#ECF0F1'; ctx.fillRect(16, 0, 2, 14);
        ctx.fillRect(12, 3, 10, 1); ctx.fillRect(13, 6, 8, 1);

        cv.refresh();
    }

    createBungalowTexture() {
        var cv  = this.textures.createCanvas('house_bungalow', 48, 52);
        var ctx = cv.context;

        // House body
        ctx.fillStyle = '#F5CBA7'; ctx.fillRect(2, 18, 44, 34);
        ctx.fillStyle = '#E59866'; ctx.fillRect(2, 18, 2, 34);

        // Front porch veranda & door
        ctx.fillStyle = '#6E2C00'; ctx.fillRect(6, 26, 12, 26); // door
        ctx.fillStyle = '#F39C12'; ctx.fillRect(14, 38, 2, 2);  // doorknob

        // Jalousie window
        ctx.fillStyle = '#FFFFFF'; ctx.fillRect(24, 26, 18, 16);
        ctx.fillStyle = '#AED6F1'; ctx.fillRect(25, 27, 16, 14);
        ctx.fillStyle = '#5D6D7E';
        for (var j = 30; j < 41; j += 3) {
            ctx.fillRect(25, j, 16, 1);
        }

        // Green pitched metal roof
        ctx.fillStyle = '#1E8449';
        ctx.beginPath();
        ctx.moveTo(0, 18); ctx.lineTo(24, 4); ctx.lineTo(48, 18);
        ctx.closePath(); ctx.fill();
        ctx.fillStyle = '#27AE60';
        ctx.beginPath();
        ctx.moveTo(2, 17); ctx.lineTo(24, 6); ctx.lineTo(46, 17);
        ctx.closePath(); ctx.fill();

        cv.refresh();
    }

    createColoredTexture(key, width, height, color) {
        var canvas = this.textures.createCanvas(key, width, height);
        var ctx    = canvas.context;
        // Ground tiles get crack detail; others get plain fill
        if (key === 'ground_tile') {
            ctx.fillStyle = '#708090'; ctx.fillRect(0, 0, width, height);
            ctx.strokeStyle = '#5a6876'; ctx.lineWidth = 1;
            ctx.beginPath(); ctx.moveTo(0, 16); ctx.lineTo(10, 16); ctx.stroke();
            ctx.beginPath(); ctx.moveTo(20, 8); ctx.lineTo(32, 8);  ctx.stroke();
            ctx.beginPath(); ctx.moveTo(8, 24); ctx.lineTo(24, 24); ctx.stroke();
            ctx.strokeStyle = '#000'; ctx.lineWidth = 1;
            ctx.strokeRect(0, 0, width, height);
        } else if (key === 'ground_tile_mud') {
            ctx.fillStyle = '#8B4513'; ctx.fillRect(0, 0, width, height);
            ctx.fillStyle = '#7a3a0e';
            ctx.fillRect(2, 6, 6, 2); ctx.fillRect(18, 14, 8, 2); ctx.fillRect(10, 22, 6, 2);
            ctx.strokeStyle = '#000'; ctx.lineWidth = 1;
            ctx.strokeRect(0, 0, width, height);
        } else {
            ctx.fillStyle   = color;
            ctx.fillRect(0, 0, width, height);
            ctx.strokeStyle = '#000000'; ctx.lineWidth = 1;
            ctx.strokeRect(0, 0, width, height);
        }
        canvas.refresh();
    }

    createSariSariStoreTexture() {
        var canvas = this.textures.createCanvas('sari_sari_store', 96, 80);
        var ctx    = canvas.context;

        // Wooden wall base
        ctx.fillStyle = '#8D6E63'; ctx.fillRect(4, 24, 88, 56);
        ctx.fillStyle = '#6D4C41';
        for (var y = 28; y < 80; y += 8) {
            ctx.fillRect(4, y, 88, 1); // plank lines
        }

        // Corrugated tin roof canopy with wooden struts
        ctx.fillStyle = '#BDC3C7';
        ctx.beginPath();
        ctx.moveTo(0, 24); ctx.lineTo(48, 4); ctx.lineTo(96, 24); ctx.closePath(); ctx.fill();
        ctx.fillStyle = '#95A5A6';
        for (var rx = 10; rx < 90; rx += 8) {
            ctx.fillRect(rx, 10, 2, 14);
        }

        // Signboard
        ctx.fillStyle = '#F39C12'; ctx.fillRect(16, 26, 64, 12);
        ctx.strokeStyle = '#D35400'; ctx.lineWidth = 1; ctx.strokeRect(16, 26, 64, 12);
        ctx.fillStyle = '#FFFFFF'; ctx.font = 'bold 7px Courier New'; ctx.textAlign = 'center';
        ctx.fillText('SARI-SARI STORE', 48, 35);

        // Store front counter window
        ctx.fillStyle = '#1a1a2e'; ctx.fillRect(14, 42, 68, 26);
        ctx.fillStyle = '#D7CCC8'; ctx.fillRect(12, 64, 72, 6); // counter ledge

        // Glass candy / snack jars on counter
        ctx.fillStyle = '#E74C3C'; ctx.fillRect(16, 56, 8, 8); // Red candy jar
        ctx.fillStyle = '#F1C40F'; ctx.fillRect(28, 56, 8, 8); // Yellow sweet jar
        ctx.fillStyle = '#2ECC71'; ctx.fillRect(40, 56, 8, 8); // Green candy jar

        // Hanging snack chip bags (Chippy, Piattos)
        var chipColors = ['#E74C3C', '#3498DB', '#F1C40F', '#9B59B6', '#E67E22'];
        for (var c = 0; c < 5; c++) {
            ctx.fillStyle = chipColors[c];
            ctx.fillRect(52 + c * 5, 44, 4, 7);
            ctx.fillStyle = '#FFFFFF';
            ctx.fillRect(52 + c * 5, 45, 4, 1);
        }

        // Coca-Cola red banner on side
        ctx.fillStyle = '#C0392B'; ctx.fillRect(4, 42, 8, 30);
        ctx.fillStyle = '#FFFFFF'; ctx.fillRect(6, 44, 4, 2);

        canvas.refresh();
    }

    createBahayKuboTexture() {
        var canvas = this.textures.createCanvas('bahay_kubo', 80, 70);
        var ctx    = canvas.context;

        // Bamboo stilts / posts lifting house
        ctx.fillStyle = '#795548';
        ctx.fillRect(12, 45, 6, 25);
        ctx.fillRect(36, 45, 6, 25);
        ctx.fillRect(62, 45, 6, 25);

        // Bamboo floor base
        ctx.fillStyle = '#8D6E63'; ctx.fillRect(8, 42, 64, 5);

        // Woven bamboo walls (sawali)
        ctx.fillStyle = '#D7CCC8'; ctx.fillRect(12, 22, 56, 22);
        ctx.strokeStyle = '#A1887F'; ctx.lineWidth = 1;
        for (var gx = 16; gx < 68; gx += 6) {
            ctx.beginPath(); ctx.moveTo(gx, 22); ctx.lineTo(gx, 44); ctx.stroke();
        }

        // Capiz shell grid windows
        ctx.fillStyle = '#ECEFF1'; ctx.fillRect(18, 26, 14, 10);
        ctx.strokeStyle = '#8D6E63'; ctx.lineWidth = 1; ctx.strokeRect(18, 26, 14, 10);
        ctx.beginPath(); ctx.moveTo(25, 26); ctx.lineTo(25, 36); ctx.stroke();
        ctx.beginPath(); ctx.moveTo(18, 31); ctx.lineTo(32, 31); ctx.stroke();

        // Wooden door
        ctx.fillStyle = '#5D4037'; ctx.fillRect(44, 26, 12, 18);

        // Thatched nipa pyramid roof
        ctx.fillStyle = '#A1887F';
        ctx.beginPath();
        ctx.moveTo(40, 2); ctx.lineTo(78, 24); ctx.lineTo(2, 24); ctx.closePath(); ctx.fill();
        ctx.fillStyle = '#8D6E63';
        ctx.beginPath();
        ctx.moveTo(40, 2); ctx.lineTo(58, 24); ctx.lineTo(40, 24); ctx.closePath(); ctx.fill();

        // Bamboo ladder
        ctx.fillStyle = '#6D4C41';
        ctx.fillRect(46, 44, 3, 26); ctx.fillRect(54, 44, 3, 26);
        for (var st = 48; st < 70; st += 6) {
            ctx.fillRect(46, st, 10, 2);
        }

        canvas.refresh();
    }

    createPalmTreeTexture() {
        var canvas = this.textures.createCanvas('palm_tree', 48, 72);
        var ctx    = canvas.context;

        // Curved segmented trunk
        ctx.strokeStyle = '#6D4C41'; ctx.lineWidth = 6;
        ctx.beginPath();
        ctx.moveTo(24, 72);
        ctx.quadraticCurveTo(18, 48, 24, 24);
        ctx.stroke();

        // Trunk segment lines
        ctx.strokeStyle = '#4E342E'; ctx.lineWidth = 1;
        for (var ty = 30; ty < 70; ty += 6) {
            ctx.beginPath(); ctx.moveTo(18, ty); ctx.lineTo(28, ty); ctx.stroke();
        }

        // Brown coconut cluster
        ctx.fillStyle = '#5D4037';
        ctx.beginPath(); ctx.arc(21, 25, 4, 0, Math.PI * 2); ctx.fill();
        ctx.beginPath(); ctx.arc(27, 26, 4, 0, Math.PI * 2); ctx.fill();
        ctx.beginPath(); ctx.arc(24, 28, 3.5, 0, Math.PI * 2); ctx.fill();

        // Radiating palm fronds
        var fronds = [
            { x1: 24, y1: 24, cx: 8,  cy: 8,  x2: 2,  y2: 20 },
            { x1: 24, y1: 24, cx: 40, cy: 8,  x2: 46, y2: 20 },
            { x1: 24, y1: 24, cx: 24, cy: 2,  x2: 24, y2: 6  },
            { x1: 24, y1: 24, cx: 4,  cy: 22, x2: 0,  y2: 34 },
            { x1: 24, y1: 24, cx: 44, cy: 22, x2: 48, y2: 34 }
        ];
        fronds.forEach((f, idx) => {
            ctx.strokeStyle = idx % 2 === 0 ? '#27AE60' : '#2ECC71';
            ctx.lineWidth = 3.5;
            ctx.beginPath();
            ctx.moveTo(f.x1, f.y1);
            ctx.quadraticCurveTo(f.cx, f.cy, f.x2, f.y2);
            ctx.stroke();
        });

        canvas.refresh();
    }

    createStreetlampTexture() {
        var canvas = this.textures.createCanvas('streetlamp', 24, 90);
        var ctx    = canvas.context;

        // Cast iron black pole
        ctx.fillStyle = '#2C3E50'; ctx.fillRect(10, 14, 4, 76);
        ctx.fillRect(6, 84, 12, 6); // base pedestal

        // Curved lamp arm
        ctx.fillRect(6, 6, 12, 4);
        ctx.fillRect(4, 8, 4, 8);

        // Glass lantern
        ctx.fillStyle = '#F1C40F'; ctx.fillRect(2, 14, 8, 10);
        ctx.fillStyle = '#FFFFFF'; ctx.fillRect(4, 16, 4, 6);
        ctx.strokeStyle = '#2C3E50'; ctx.lineWidth = 1;
        ctx.strokeRect(2, 14, 8, 10);

        canvas.refresh();
    }

    createCharacterTexture(key, bodyColor, skinColor) {
        var canvas = this.textures.createCanvas(key, 32, 48);
        var ctx    = canvas.context;

        // Head
        ctx.fillStyle = skinColor; ctx.fillRect(10, 4, 12, 12);

        if (key === 'responder') {
            // DRRMC Red Rescue Helmet
            ctx.fillStyle = '#E74C3C'; ctx.fillRect(8, 2, 16, 6);
            ctx.fillStyle = '#C0392B'; ctx.fillRect(6, 6, 20, 2); // helmet rim
            ctx.fillStyle = '#F1C40F'; ctx.fillRect(14, 3, 4, 2); // crest
        } else if (key === 'elderly') {
            // Lola Silver Hair Bun & Glasses
            ctx.fillStyle = '#BDC3C7'; ctx.fillRect(10, 2, 12, 6);
            ctx.fillStyle = '#95A5A6'; ctx.fillRect(13, 0, 6, 4); // top bun
            // Glasses
            ctx.strokeStyle = '#F1C40F'; ctx.lineWidth = 1;
            ctx.strokeRect(11, 7, 4, 3); ctx.strokeRect(17, 7, 4, 3);
            ctx.beginPath(); ctx.moveTo(15, 8); ctx.lineTo(17, 8); ctx.stroke();
        } else if (key === 'vendor') {
            // Filipina Ate with Red Floral Head Bandana
            ctx.fillStyle = '#E74C3C'; ctx.fillRect(9, 2, 14, 5);
            ctx.fillStyle = '#F1C40F'; ctx.fillRect(11, 3, 2, 2); ctx.fillRect(17, 3, 2, 2);
        } else if (key === 'tech_volunteer') {
            // UC CCS Tech Volunteer — Blue Cap & Glasses
            ctx.fillStyle = '#1E88E5'; ctx.fillRect(9, 2, 14, 5);
            ctx.fillStyle = '#F1C40F'; ctx.fillRect(8, 6, 6, 1.5); // visor
            ctx.strokeStyle = '#34495E'; ctx.lineWidth = 1;
            ctx.strokeRect(11, 7, 4, 3); ctx.strokeRect(17, 7, 4, 3);
        } else if (key === 'child') {
            // Child Cap
            ctx.fillStyle = '#2980B9'; ctx.fillRect(9, 3, 14, 4);
            ctx.fillStyle = '#E74C3C'; ctx.fillRect(7, 6, 8, 1.5);
        } else {
            // Standard Hair
            ctx.fillStyle = '#2C3E50'; ctx.fillRect(10, 3, 12, 4);
        }

        // Eyes & Smile
        ctx.fillStyle = '#000'; ctx.fillRect(12, 8, 2, 2); ctx.fillRect(18, 8, 2, 2);
        ctx.fillStyle = '#FFFFFF'; ctx.fillRect(13, 8, 1, 1); ctx.fillRect(19, 8, 1, 1);
        ctx.fillStyle = '#8B4513'; ctx.fillRect(13, 12, 6, 1);

        // Body Outfit
        if (key === 'responder') {
            // High-Vis Orange DRRMC Rescue Vest
            ctx.fillStyle = '#FF5722'; ctx.fillRect(8, 16, 16, 16);
            // Reflective Yellow Safety Stripes
            ctx.fillStyle = '#FFFF00';
            ctx.fillRect(8, 20, 16, 2);
            ctx.fillRect(8, 26, 16, 2);
            // Walkie-Talkie on shoulder
            ctx.fillStyle = '#2C3E50'; ctx.fillRect(6, 15, 3, 6);
            ctx.fillStyle = '#BDC3C7'; ctx.fillRect(7, 12, 1, 3); // antenna
        } else if (key === 'vendor') {
            // Striped blouse with Red Apron & Coin Pouch
            ctx.fillStyle = '#F39C12'; ctx.fillRect(8, 16, 16, 6);
            ctx.fillStyle = '#E74C3C'; ctx.fillRect(8, 22, 16, 10); // apron
            ctx.fillStyle = '#FFFFFF'; ctx.fillRect(12, 24, 8, 5);  // apron pocket
        } else if (key === 'elderly') {
            // Purple Floral Duster Dress
            ctx.fillStyle = '#9B59B6'; ctx.fillRect(8, 16, 16, 18);
            ctx.fillStyle = '#F1C40F'; ctx.fillRect(11, 20, 2, 2); ctx.fillRect(17, 24, 2, 2);
            // Wooden Walking Cane
            ctx.fillStyle = '#795548'; ctx.fillRect(26, 22, 2, 24);
            ctx.fillRect(24, 22, 4, 2);
        } else if (key === 'tech_volunteer') {
            // UC Blue Hoodie with Gold Accents
            ctx.fillStyle = '#1E88E5'; ctx.fillRect(8, 16, 16, 16);
            ctx.fillStyle = '#F1C40F'; ctx.fillRect(14, 16, 4, 16); // gold stripe
            // Backpack straps
            ctx.fillStyle = '#37474F'; ctx.fillRect(8, 16, 2, 14); ctx.fillRect(22, 16, 2, 14);
        } else {
            ctx.fillStyle = bodyColor; ctx.fillRect(8, 16, 16, 16);
        }

        // Arms
        ctx.fillStyle = skinColor; ctx.fillRect(4, 17, 4, 10); ctx.fillRect(24, 17, 4, 10);

        // Legs
        ctx.fillStyle = '#2C3E50'; ctx.fillRect(10, 32, 5, 11); ctx.fillRect(17, 32, 5, 11);

        // Shoes
        ctx.fillStyle = '#5D4037'; ctx.fillRect(9, 43, 7, 5); ctx.fillRect(17, 43, 7, 5);

        canvas.refresh();
    }

    createResQPlugTexture() {
        var canvas = this.textures.createCanvas('resqplug', 56, 28);
        var ctx    = canvas.context;

        // Metallic USB-C connector (silver housing + gold-plated pins)
        ctx.fillStyle = '#BDC3C7'; ctx.fillRect(0, 8, 14, 12);
        ctx.fillStyle = '#7F8C8D'; ctx.fillRect(2, 10, 10, 8);
        ctx.fillStyle = '#F1C40F'; ctx.fillRect(4, 12, 6, 4); // gold pins

        // Main PCB body (Matte Navy Enclosure)
        ctx.fillStyle = '#0D1B2A'; ctx.fillRect(14, 2, 38, 24);
        ctx.strokeStyle = '#1B263B'; ctx.lineWidth = 1.5;
        ctx.strokeRect(14, 2, 38, 24);

        // ESP32-S3 Microcontroller Chip
        ctx.fillStyle = '#1E293B'; ctx.fillRect(18, 6, 14, 16);
        ctx.fillStyle = '#64748B'; ctx.fillRect(19, 7, 12, 14);
        ctx.fillStyle = '#CBD5E1';
        [8, 12, 16].forEach(py => {
            ctx.fillRect(16, py, 2, 2); ctx.fillRect(32, py, 2, 2);
        });

        // SX1276 LoRa RF Metal Shield Can
        ctx.fillStyle = '#94A3B8'; ctx.fillRect(35, 6, 12, 10);
        ctx.fillStyle = '#64748B'; ctx.fillRect(36, 7, 10, 8);

        // Multi-color Status LEDs (Power: Red, Mesh: Green, RF: Cyan)
        ctx.fillStyle = '#EF4444'; ctx.fillRect(36, 18, 3, 3); // Red (Power)
        ctx.fillStyle = '#10B981'; ctx.fillRect(41, 18, 3, 3); // Green (Mesh)
        ctx.fillStyle = '#06B6D4'; ctx.fillRect(46, 18, 3, 3); // Cyan (RF)

        // Micro Whip Antenna Stub with Gold U.FL Connector
        ctx.fillStyle = '#F1C40F'; ctx.fillRect(48, 8, 2, 2); // U.FL gold
        ctx.fillStyle = '#1E293B'; ctx.fillRect(52, 0, 4, 10);
        ctx.fillRect(50, 0, 6, 3); // antenna cap

        canvas.refresh();
    }

    createPhoneTexture() {
        var canvas = this.textures.createCanvas('phone', 24, 40);
        var ctx    = canvas.context;

        // Phone body with metallic chamfer border
        ctx.fillStyle = '#0F172A'; ctx.fillRect(0, 0, 24, 40);
        ctx.fillStyle = '#334155'; ctx.fillRect(1, 1, 22, 38);
        ctx.fillStyle = '#020617'; ctx.fillRect(2, 2, 20, 36);

        // Status bar with tiny battery and signal indicators
        ctx.fillStyle = '#1E293B'; ctx.fillRect(2, 2, 20, 4);
        ctx.fillStyle = '#10B981'; ctx.fillRect(16, 3, 4, 2); // green battery indicator
        ctx.fillStyle = '#38BDF8'; ctx.fillRect(4, 4, 1, 1); ctx.fillRect(6, 3, 1, 2); ctx.fillRect(8, 2, 1, 3); // signal bars

        // Screen display (OLED black/blue emergency UI)
        ctx.fillStyle = '#0B132B'; ctx.fillRect(2, 6, 20, 26);
        ctx.fillStyle = '#1C2541'; ctx.fillRect(3, 7, 18, 24);

        // Screen diagonal glass reflection sheen
        ctx.fillStyle = 'rgba(255, 255, 255, 0.15)';
        ctx.beginPath();
        ctx.moveTo(3, 7); ctx.lineTo(12, 7); ctx.lineTo(3, 20);
        ctx.closePath(); ctx.fill();

        // Front camera dot & earpiece speaker grill
        ctx.fillStyle = '#020617'; ctx.fillRect(10, 2, 4, 1);
        ctx.fillStyle = '#38BDF8'; ctx.fillRect(11, 2, 1, 1); // camera lens reflection

        // Bottom bezel with home navigation pill
        ctx.fillStyle = '#1E293B'; ctx.fillRect(2, 32, 20, 6);
        ctx.fillStyle = '#64748B'; ctx.fillRect(9, 34, 6, 2); // home indicator line

        // USB-C female port with gold pin contacts
        ctx.fillStyle = '#475569'; ctx.fillRect(8, 38, 8, 2);
        ctx.fillStyle = '#020617'; ctx.fillRect(9, 38, 6, 2);
        ctx.fillStyle = '#F59E0B'; ctx.fillRect(10, 38, 4, 1); // gold contacts

        canvas.refresh();
    }

    createSignalTexture() {
        var canvas = this.textures.createCanvas('signal', 64, 64);
        var ctx    = canvas.context;
        for (var i = 1; i <= 4; i++) {
            ctx.strokeStyle = `rgba(0,255,136,${1 - i * 0.18})`;
            ctx.lineWidth   = 2;
            ctx.beginPath(); ctx.arc(32, 32, i * 8, 0, Math.PI * 2); ctx.stroke();
        }
        ctx.fillStyle = '#00FF88'; ctx.fillRect(29, 29, 6, 6);
        ctx.fillStyle = '#FFFFFF'; ctx.fillRect(30, 30, 2, 2);
        canvas.refresh();
    }

    createMessageBubble(key, color, text) {
        var canvas = this.textures.createCanvas(key, 80, 32);
        var ctx    = canvas.context;
        ctx.fillStyle = color;
        if (ctx.roundRect) {
            ctx.beginPath(); ctx.roundRect(0, 0, 80, 32, 8); ctx.fill();
        } else {
            ctx.fillRect(0, 0, 80, 32);
        }
        ctx.fillStyle = 'rgba(255,255,255,0.2)'; ctx.fillRect(4, 2, 72, 6);
        ctx.fillStyle = '#FFFFFF'; ctx.font = 'bold 14px Courier New'; ctx.textAlign = 'center';
        ctx.fillText(text, 40, 22);
        canvas.refresh();
    }

    createTreeTexture() {
        var canvas = this.textures.createCanvas('tree', 32, 48);
        var ctx    = canvas.context;
        ctx.fillStyle = '#6D4C41'; ctx.fillRect(12, 24, 8, 24);
        ctx.fillStyle = '#1E8449';
        ctx.beginPath(); ctx.moveTo(16, 4); ctx.lineTo(31, 26); ctx.lineTo(2, 26); ctx.closePath(); ctx.fill();
        ctx.fillStyle = '#27AE60';
        ctx.beginPath(); ctx.moveTo(16, 0); ctx.lineTo(30, 24); ctx.lineTo(2, 24); ctx.closePath(); ctx.fill();
        ctx.fillStyle = '#2ECC71';
        ctx.beginPath(); ctx.moveTo(16, 0); ctx.lineTo(22, 12); ctx.lineTo(13, 12); ctx.closePath(); ctx.fill();
        canvas.refresh();
    }

    createJeepneyTexture() {
        var canvas = this.textures.createCanvas('jeepney', 110, 44);
        var ctx    = canvas.context;

        // Lower chassis & fenders
        ctx.fillStyle = '#C0392B'; ctx.fillRect(0, 10, 110, 24);
        ctx.fillStyle = '#E74C3C'; ctx.fillRect(2, 12, 106, 20);

        // Philippine flag style side decals (Blue & Yellow stripes)
        ctx.fillStyle = '#0038A8'; ctx.fillRect(2, 22, 106, 4);
        ctx.fillStyle = '#FCD116'; ctx.fillRect(2, 26, 106, 3);

        // Chrome hood & stainless steel horse ornament
        ctx.fillStyle = '#BDC3C7'; ctx.fillRect(0, 14, 18, 16);
        ctx.fillStyle = '#FFFFFF'; ctx.fillRect(4, 8, 6, 6); // Silver horse figurine

        // Roof cabin
        ctx.fillStyle = '#922B21'; ctx.fillRect(16, 0, 88, 14);
        ctx.fillStyle = '#C0392B'; ctx.fillRect(18, 1, 84, 12);

        // Roof luggage rack & spare tire
        ctx.fillStyle = '#7F8C8D'; ctx.fillRect(24, 0, 72, 2);
        ctx.fillStyle = '#1C2833'; ctx.fillRect(80, 0, 12, 3);

        // Passenger windows
        ctx.fillStyle = '#AED6F1';
        [24, 40, 56, 72].forEach(x => {
            ctx.fillRect(x, 14, 12, 10);
            ctx.strokeStyle = '#2C3E50'; ctx.lineWidth = 1; ctx.strokeRect(x, 14, 12, 10);
        });

        // Front windshield & Route Signboard
        ctx.fillStyle = '#D6EAF8'; ctx.fillRect(88, 4, 16, 18);
        ctx.strokeStyle = '#2C3E50'; ctx.lineWidth = 1; ctx.strokeRect(88, 4, 16, 18);

        // Route placard
        ctx.fillStyle = '#F1C40F'; ctx.fillRect(84, 14, 24, 7);
        ctx.fillStyle = '#000000'; ctx.font = 'bold 5px monospace'; ctx.textAlign = 'center';
        ctx.fillText('EXPRESS', 96, 19);

        // Wheels with chrome hubcaps
        ctx.fillStyle = '#1C2833';
        [24, 88].forEach(cx => {
            ctx.beginPath(); ctx.arc(cx, 36, 8, 0, Math.PI * 2); ctx.fill();
            ctx.fillStyle = '#BDC3C7';
            ctx.beginPath(); ctx.arc(cx, 36, 4, 0, Math.PI * 2); ctx.fill();
            ctx.fillStyle = '#1C2833';
        });

        // Headlights & Taillights
        ctx.fillStyle = '#F1C40F'; ctx.fillRect(0, 16, 4, 8);
        ctx.fillStyle = '#E74C3C'; ctx.fillRect(106, 16, 4, 8);

        canvas.refresh();
    }
}

// ============================================================
// SCENE 1: Peaceful Morning
// ============================================================
class Scene1PeacefulMorning extends SceneBase {
    constructor() { super('Scene1PeacefulMorning'); }

    create() {
        updateProgressBar(0);
        this.cameras.main.fadeIn(1200);
        
        soundManager.crossfadeToMusic('calm');
        this.add.image(GAME_WIDTH / 2, GAME_HEIGHT / 2, 'sky_bg');

        // Sun with golden glow
        this.add.circle(840, 70, 60, 0xFFEB3B, 0.18);
        var sun = this.add.circle(840, 70, 36, 0xFFF176, 0.95);
        this.tweens.add({ targets: sun, scaleX: 1.12, scaleY: 1.12, alpha: 0.85, duration: 2200, yoyo: true, repeat: -1, ease: 'Sine.easeInOut' });

        // Morning tropical sunbeam light shafts
        for (var sb = 0; sb < 3; sb++) {
            var beam = this.add.polygon(840, 70, [0, 0, -380 - sb * 160, GAME_HEIGHT, -250 - sb * 160, GAME_HEIGHT], 0xFFEEAA, 0.08);
            this.tweens.add({ targets: beam, alpha: { from: 0.05, to: 0.12 }, duration: 2400 + sb * 600, yoyo: true, repeat: -1, ease: 'Sine.easeInOut' });
        }

        // Mountain ridge silhouette (multi-plane parallax with atmospheric morning haze)
        this.addMountainBackdrop(GAME_HEIGHT - 170, 0.25, 0x1B2332);
        this.addMountainBackdrop(GAME_HEIGHT - 150, 0.45, 0x2C3E50);
        
        // Drifting morning clouds
        this.addClouds(25, 100, 6);
        
        // Flying birds in peaceful morning sky
        this.addBirds(4);
        
        // Multi-layered authentic Philippine town & residential backdrop
        this.addDetailedCityBackdrop('morning');

        // Rising cooking smoke from barangay homes & bakery
        this.addChimneySmoke(180, GAME_HEIGHT - 110, 4);
        this.addChimneySmoke(700, GAME_HEIGHT - 110, 4);
        this.addChimneySmoke(860, GAME_HEIGHT - 100, 3);

        // Background coconut palm trees & Calamansi fruit trees
        this.addPalmTree(60,  GAME_HEIGHT - 65, 1.15);
        this.addPalmTree(490, GAME_HEIGHT - 65, 1.0);
        this.addPalmTree(910, GAME_HEIGHT - 65, 1.15);
        this.addCalamansiTree(360, GAME_HEIGHT - 60, 1.0);
        this.addCalamansiTree(780, GAME_HEIGHT - 60, 1.0);

        // Drifting vibrant Bougainvillea flower petals in morning air
        this.addDriftingPetals(14);

        // Authentic Community Places: Welcome Arch, Tanod Outpost, Sari-Sari Store, Panaderia & Bahay Kubo
        this.addWelcomeArch(480, GAME_HEIGHT - 95);
        this.addTanodOutpost(80, GAME_HEIGHT - 65);
        this.addSariSariStore(180, GAME_HEIGHT - 65);
        this.addPanaderia(700, GAME_HEIGHT - 65);
        this.addBahayKubo(860, GAME_HEIGHT - 60);

        // Parked passenger Tricycles by Sari-Sari store and curb
        this.addTricycle(105, GAME_HEIGHT - 52);
        this.addTricycle(390, GAME_HEIGHT - 45);

        // Street basketball hoop & playing children
        this.addBasketballHoop(560, GAME_HEIGHT - 60);
        var childA = this.add.image(535, GAME_HEIGHT - 62, 'child').setDisplaySize(24, 36);
        var childB = this.add.image(585, GAME_HEIGHT - 62, 'child').setDisplaySize(24, 36).setFlipX(true);
        var bball = this.add.circle(550, GAME_HEIGHT - 38, 4.5, 0xE67E22).setStrokeStyle(1, 0xD35400);
        this.tweens.add({ targets: bball, y: GAME_HEIGHT - 58, duration: 280, yoyo: true, repeat: -1, ease: 'Quad.easeOut' });
        this.tweens.add({ targets: childA, y: childA.y - 5, duration: 280, yoyo: true, repeat: -1, ease: 'Sine.easeInOut' });
        this.tweens.add({ targets: childB, scaleY: { from: 1, to: 0.88 }, duration: 400, yoyo: true, repeat: -1 });

        // Cute sleeping Aspin dog on sidewalk curb & authentic roosters
        this.addAspinDog(330, GAME_HEIGHT - 34);
        this.addRooster(310, GAME_HEIGHT - 32);
        this.addRooster(760, GAME_HEIGHT - 32);

        // Streetlamp
        this.addStreetlamp(620, GAME_HEIGHT - 60);

        // Foreground street pavement & utility poles
        this.addRoadPavement();
        this.addElectricPoles();

        // Characters talking outside Sari-Sari Store
        var vendor   = this.add.image(235, GAME_HEIGHT - 68, 'vendor').setDisplaySize(32, 48);
        var villager = this.add.image(300, GAME_HEIGHT - 68, 'villager').setDisplaySize(32, 48);
        this.characters = { Vendor: vendor, Villager: villager };

        // Idle character breathing
        this.tweens.add({ targets: vendor, y: vendor.y - 2, duration: 650, yoyo: true, repeat: -1, ease: 'Sine.easeInOut' });
        this.tweens.add({ targets: villager, y: villager.y - 2, duration: 750, yoyo: true, repeat: -1, ease: 'Sine.easeInOut', delay: 200 });

        // Walking pedestrian with grocery basket walking across background
        var ped = this.add.image(GAME_WIDTH + 40, GAME_HEIGHT - 66, 'villager').setDisplaySize(28, 42).setTint(0x95A5A6);
        this.tweens.add({ targets: ped, x: -60, duration: 9200, ease: 'Linear' });
        this.tweens.add({ targets: ped, y: ped.y - 3, angle: { from: -4, to: 4 }, duration: 240, yoyo: true, repeat: -1 });

        // Animated Philippine jeepney driving past with suspension bounce & smoke
        this.addAnimatedJeepney(-100, GAME_WIDTH + 140, GAME_HEIGHT - 38, 10000, 800);

        // Taho vendor walking across street carrying buckets on bamboo yoke
        this.addTahoVendor(-60, GAME_WIDTH + 80, GAME_HEIGHT - 65, 11000);

        // Festive Philippine fiesta flags (banderitas with flutter)
        this.addBanderitas(90);

        // Dialogue sequence (Classic Paper White Comic: overhead above characters with companion lateral clearance)
        playDialogue(this, 'scene1', speaker => speaker === 'Vendor'
            ? { x: 185, y: 390, charX: 235, charY: 444, width: 200 }
            : { x: 350, y: 390, charX: 300, charY: 444, width: 215 });

        // Automated transition to Scene 2
        this.transitionTo('Scene2TyphoonApproaches', 13500);
    }
}

// ============================================================
// SCENE 2: Typhoon Approaches
// ============================================================
class Scene2TyphoonApproaches extends SceneBase {
    constructor() { super('Scene2TyphoonApproaches'); }

    create() {
        updateProgressBar(1);
        this.cameras.main.fadeIn(600);
        soundManager.crossfadeToMusic('tense');
        this.add.image(GAME_WIDTH / 2, GAME_HEIGHT / 2, 'storm_bg');

        // Atmospheric storm darkening vignette
        var vignette = this.add.rectangle(GAME_WIDTH / 2, GAME_HEIGHT / 2, GAME_WIDTH, GAME_HEIGHT, 0x050811, 0).setDepth(2);
        this.tweens.add({ targets: vignette, alpha: 0.55, duration: 4500, ease: 'Quad.easeInOut' });

        // Cascading rainwater drips along storefront eaves
        this.time.addEvent({
            delay: 110,
            callback: () => {
                var rx = Phaser.Math.Between(70, 890);
                var drip = this.add.rectangle(rx, 360, 1.5, 7, 0x85C1E9, 0.65);
                this.tweens.add({ targets: drip, y: GAME_HEIGHT - 30, alpha: 0, duration: 340, ease: 'Power1', onComplete: () => drip.destroy() });
            },
            loop: true
        });

        // Fast-drifting low-lying storm wind mist across pavement
        for (var m = 0; m < 5; m++) {
            var mist = this.add.ellipse(Phaser.Math.Between(-100, GAME_WIDTH), GAME_HEIGHT - 35, Phaser.Math.Between(90, 170), 16, 0xCAD3C8, 0.22);
            this.tweens.add({ targets: mist, x: GAME_WIDTH + 200, duration: Phaser.Math.Between(2200, 3800), repeat: -1, delay: m * 600 });
        }

        // Dark mountain silhouette
        this.addMountainBackdrop(GAME_HEIGHT - 170, 0.25, 0x1b2332);

        // Multi-layered authentic Philippine town & residential backdrop (storm silhouette)
        this.addDetailedCityBackdrop('storm');

        // Road pavement with rain puddles
        this.addRoadPavement(GAME_HEIGHT - 28);
        this.addGroundTiles('ground_tile_mud', 0.7);

        // Swaying electric poles
        var poles = this.addElectricPoles([100, 480, 830], GAME_HEIGHT - 110);
        poles.forEach((p, i) => {
            this.tweens.add({ targets: p, angle: { from: -4, to: 4 }, duration: 400 + i * 80, yoyo: true, repeat: -1, ease: 'Sine.easeInOut' });
        });

        // Typhoon spiral indicator (top-right)
        var spiral = this.add.graphics().setPosition(GAME_WIDTH - 70, 60);
        spiral.lineStyle(3, 0xE74C3C, 0.8);
        for (var r = 8; r <= 28; r += 8) {
            spiral.strokeCircle(0, 0, r);
        }
        this.tweens.add({ targets: spiral, angle: 360, duration: 3000, repeat: -1, ease: 'Linear' });
        this.add.text(GAME_WIDTH - 70, 95, 'TYPHOON', { fontSize: '13px', fontFamily: "'Press Start 2P', monospace", color: '#E74C3C', fontStyle: 'bold' }).setOrigin(0.5);

        // Dark storm clouds entering from left
        for (var c = 0; c < 6; c++) {
            var stormCloud = this.add.ellipse(
                Phaser.Math.Between(-300, 200),
                Phaser.Math.Between(20, 110),
                Phaser.Math.Between(160, 260), Phaser.Math.Between(40, 65),
                0x1e272e, 0.9
            );
            this.tweens.add({ targets: stormCloud, x: GAME_WIDTH + 300, duration: Phaser.Math.Between(8000, 14000), repeat: -1 });
        }

        // Flying storm debris (corrugated tin sheets / yero & leaves)
        this.addFlyingDebris(10);

        // Peeling corrugated tin roof sheets (yero) ripping off roofs in high gale
        for (var y = 0; y < 4; y++) {
            var yeroSheet = this.add.image(Phaser.Math.Between(100, 700), GAME_HEIGHT - 120, 'yero').setDisplaySize(28, 14);
            this.tweens.add({
                targets: yeroSheet,
                x: GAME_WIDTH + 180,
                y: '-=240',
                angle: 720,
                duration: 1800 + y * 500,
                delay: 1000 + y * 1100,
                repeat: -1
            });
        }

        // Two-layer rain for depth
        soundManager.playRain();
        soundManager.playWind();
        this.addRainLayer(130, 9,  1, 0.35);   // far — slower, lighter
        this.addRainLayer(90,  16, 3, 0.75);   // near — faster, darker

        // Swirling hurricane wind streaks
        for (var w = 0; w < 16; w++) {
            var sx = Phaser.Math.Between(0, GAME_WIDTH);
            var sy = Phaser.Math.Between(0, GAME_HEIGHT);
            var streak = this.add.line(0, 0, sx, sy, sx + Phaser.Math.Between(50, 110), sy + Phaser.Math.Between(5, 18), 0xFFFFFF, 0.22).setLineWidth(1);
            this.tweens.add({ targets: streak, x: GAME_WIDTH + 150, duration: Phaser.Math.Between(350, 800), repeat: -1, repeatDelay: Phaser.Math.Between(100, 500), delay: Phaser.Math.Between(0, 1800) });
        }

        // Lightning flash (color-varied)
        this.lightningBg = this.add.rectangle(GAME_WIDTH / 2, GAME_HEIGHT / 2, GAME_WIDTH, GAME_HEIGHT, 0xDDEEFF, 0);
        this.time.addEvent({
            delay: 2600,
            callback: () => {
                soundManager.playThunder();
                this.cameras.main.shake(320, 0.015);
                this.tweens.add({ targets: this.lightningBg, alpha: { from: 0.85, to: 0 }, duration: 220, ease: 'Power2' });
            },
            loop: true
        });

        // Severely swaying trees & whipping palm trees
        for (var i = 0; i < 3; i++) {
            var tree = this.add.image(i * 350 + 60, GAME_HEIGHT - 55, 'tree').setDisplaySize(32, 48).setTint(0x1a3d1a);
            this.tweens.add({ targets: tree, angle: { from: -18, to: 18 }, duration: 340, yoyo: true, repeat: -1, ease: 'Sine.easeInOut' });
        }
        var palmStorm = this.addPalmTree(140, GAME_HEIGHT - 65, 1.1).setTint(0x1b2d1b);
        this.tweens.add({ targets: palmStorm, angle: { from: -20, to: 15 }, duration: 320, yoyo: true, repeat: -1, ease: 'Sine.easeInOut' });

        // Emergency Evacuation Route Sign shaking violently
        var evacSign = this.addEvacSign(780, GAME_HEIGHT - 55);
        this.tweens.add({ targets: evacSign, angle: { from: -8, to: 8 }, duration: 180, yoyo: true, repeat: -1 });

        // Emergency Siren Megaphone Pole with flashing orange beacon
        this.addSirenPole(100, GAME_HEIGHT - 70);

        // Fleeing Tricycle speeding past with family to safety
        var evacTri = this.addTricycle(-60, GAME_HEIGHT - 44);
        this.tweens.add({ targets: evacTri, x: GAME_WIDTH + 80, duration: 3200, delay: 1000, ease: 'Linear' });

        // Streetlamp with flickering light cone that cuts off
        var lampObj = this.addStreetlamp(860, GAME_HEIGHT - 60);
        this.time.delayedCall(2200, () => {
            this.tweens.add({
                targets: lampObj.glow,
                alpha: { from: 0.3, to: 0 },
                duration: 120,
                yoyo: true,
                repeat: 6,
                onComplete: () => {
                    lampObj.glow.destroy();
                    soundManager.playSpark();
                }
            });
        });

        // Characters seeking shelter — running with bobbing sprint and wind-shielding posture
        var v1     = this.add.image(240, GAME_HEIGHT - 68, 'villager').setDisplaySize(32, 48);
        var child1 = this.add.image(180, GAME_HEIGHT - 68, 'child').setDisplaySize(28, 42);
        var v2     = this.add.image(70,  GAME_HEIGHT - 68, 'elderly').setDisplaySize(28, 42);
        var v3     = this.add.image(15,  GAME_HEIGHT - 68, 'villager').setDisplaySize(30, 46);
        this.villagers = { Villager: v1, Child: child1, villager: v1, child: child1 };

        // Running motion across barangay to safety
        this.tweens.add({ targets: [v1, child1, v2, v3], x: '+=440', duration: 7000, ease: 'Linear' });
        this.tweens.add({ targets: v1, y: v1.y - 6, angle: { from: 10, to: -4 }, duration: 180, yoyo: true, repeat: -1, ease: 'Sine.easeInOut' });
        this.tweens.add({ targets: child1, y: child1.y - 5, angle: { from: 12, to: -6 }, duration: 160, yoyo: true, repeat: -1, ease: 'Sine.easeInOut' });
        this.tweens.add({ targets: [v2, v3], y: '-=5', angle: { from: 14, to: -6 }, duration: 170, yoyo: true, repeat: -1 });

        // Warning text with emergency strobe pulse
        var warning = this.add.text(GAME_WIDTH / 2, 36, 'TYPHOON WARNING', { fontSize: '22px', fontFamily: "'Press Start 2P', monospace", color: '#E74C3C', fontStyle: 'bold' }).setOrigin(0.5).setAlpha(0);
        this.tweens.add({ targets: warning, alpha: { from: 0, to: 1 }, scaleX: { from: 0.95, to: 1.05 }, scaleY: { from: 0.95, to: 1.05 }, duration: 450, yoyo: true, repeat: -1 });
        this.add.text(GAME_WIDTH / 2, 72, 'Signal No. 5 — Extreme Winds & Surges', { fontSize: '16px', fontFamily: "'Share Tech Mono', monospace", color: '#F39C12' }).setOrigin(0.5);

        // Dialogue sequence (Classic Paper White Comic: overhead above running villagers)
        playDialogue(this, 'scene2', speaker => {
            var v = this.villagers[speaker] || v1;
            return { x: v.x, y: 375, charX: v.x, charY: 444, width: 210 };
        });

        this.time.delayedCall(13500, () => {
            soundManager.stopRain();
            soundManager.stopWind();
            this.cameras.main.fadeOut(1000);
            this.time.delayedCall(1000, () => this.scene.start('Scene3CommBlackout'));
        });
    }
}

// ============================================================
// SCENE 3: Communication Blackout
// ============================================================
class Scene3CommBlackout extends SceneBase {
    constructor() { super('Scene3CommBlackout'); }

    create() {
        updateProgressBar(2);
        this.cameras.main.fadeIn(600);
        if (soundManager.currentMusic !== 'tense') soundManager.crossfadeToMusic('tense');

        this.add.image(GAME_WIDTH / 2, GAME_HEIGHT / 2, 'storm_bg');

        // Damaged buildings and town houses in total electrical blackout
        this.addDetailedCityBackdrop('blackout');
        this.addSariSariStore(160, GAME_HEIGHT - 80).setTint(0x34495E);

        // Dark electrical blackout vignette (total power-grid failure)
        var blackoutVignette = this.add.rectangle(GAME_WIDTH / 2, GAME_HEIGHT / 2, GAME_WIDTH, GAME_HEIGHT, 0x02040A, 0.78).setDepth(2);
        this.tweens.add({ targets: blackoutVignette, alpha: { from: 0.78, to: 0.70 }, duration: 1800, yoyo: true, repeat: -1 });

        // Overhead high-voltage transformer electrical arc bursts
        this.time.addEvent({
            delay: 2400,
            callback: () => {
                for (var s = 0; s < 10; s++) {
                    var arc = this.add.circle(750 + Phaser.Math.Between(-12, 12), GAME_HEIGHT - 70 + Phaser.Math.Between(-8, 8), 2.5, 0x00FFFF, 0.95);
                    this.tweens.add({ targets: arc, x: arc.x + Phaser.Math.Between(-30, 30), y: arc.y + Phaser.Math.Between(-20, 20), alpha: 0, duration: 250, onComplete: () => arc.destroy() });
                }
                soundManager.playSpark();
            },
            loop: true
        });

        // Sequential power grid failure: streetlamps shorting and dying left-to-right
        var gridLamps = [
            this.addStreetlamp(80, GAME_HEIGHT - 70),
            this.addStreetlamp(480, GAME_HEIGHT - 70),
            this.addStreetlamp(880, GAME_HEIGHT - 70)
        ];
        gridLamps.forEach((lamp, idx) => {
            this.time.delayedCall(400 + idx * 500, () => {
                this.tweens.add({
                    targets: lamp.glow,
                    alpha: { from: 0.35, to: 0 },
                    duration: 80,
                    yoyo: true,
                    repeat: 4,
                    onComplete: () => {
                        if (lamp.glow) lamp.glow.destroy();
                        soundManager.playSpark();
                    }
                });
            });
        });

        // Half-submerged tricycle abandoned in flood water
        this.addTricycle(320, GAME_HEIGHT - 28).setAngle(-8).setAlpha(0.85);

        // Snapped / broken utility pole with severed sparking wire
        var brokenPole = this.add.image(750, GAME_HEIGHT - 70, 'electric_pole').setDisplaySize(28, 120).setAngle(45);
        var sparkWire = this.add.line(0, 0, 720, GAME_HEIGHT - 70, 700, GAME_HEIGHT - 25, 0xF1C40F, 0.9).setLineWidth(2);
        this.addElectricalSpark(700, GAME_HEIGHT - 25);

        // Water splash ripples when spark strikes flood water
        this.time.addEvent({
            delay: 450,
            callback: () => {
                var waterSplash = this.add.circle(700, GAME_HEIGHT - 25, 6, 0x00FFFF, 0).setStrokeStyle(1.5, 0x00FFFF, 0.7);
                this.tweens.add({ targets: waterSplash, scaleX: 3.5, scaleY: 1.5, alpha: 0, duration: 400, onComplete: () => waterSplash.destroy() });
            },
            loop: true
        });

        // Floating debris bobbing in flood water
        for (var f = 0; f < 5; f++) {
            var plank = this.add.rectangle(120 + f * 170, GAME_HEIGHT - 22, 28, 6, 0x8B4513, 0.8).setAngle(Phaser.Math.Between(-8, 8));
            this.tweens.add({
                targets: plank,
                y: plank.y - 4,
                angle: { from: -6, to: 6 },
                duration: 900 + f * 200,
                yoyo: true,
                repeat: -1,
                ease: 'Sine.easeInOut'
            });
        }

        // Buoyant storm debris bobbing in flood water (barrels, tin sheets, planks)
        var stormDebris = [
            { type: 'barrel', x: 260, color: 0x2980B9, w: 16, h: 22 },
            { type: 'yero',   x: 480, key: 'yero', w: 26, h: 12 },
            { type: 'barrel', x: 670, color: 0x27AE60, w: 16, h: 22 },
            { type: 'yero',   x: 840, key: 'yero', w: 24, h: 12 }
        ];
        stormDebris.forEach((deb, idx) => {
            var item = deb.key ? this.add.image(deb.x, GAME_HEIGHT - 22, deb.key).setDisplaySize(deb.w, deb.h)
                               : this.add.rectangle(deb.x, GAME_HEIGHT - 22, deb.w, deb.h, deb.color).setStrokeStyle(1, 0x1A5276);
            this.tweens.add({
                targets: item,
                y: item.y - 6,
                angle: { from: -8, to: 8 },
                duration: 1100 + idx * 250,
                yoyo: true,
                repeat: -1,
                ease: 'Sine.easeInOut'
            });
        });

        // Waterline foam edge caps along submerged walls
        var foamCap1 = this.add.image(160, GAME_HEIGHT - 38, 'water_foam').setDisplaySize(96, 6).setAlpha(0.75);
        var foamCap2 = this.add.image(750, GAME_HEIGHT - 38, 'water_foam').setDisplaySize(70, 6).setAlpha(0.75);
        this.tweens.add({ targets: [foamCap1, foamCap2], alpha: { from: 0.85, to: 0.4 }, duration: 900, yoyo: true, repeat: -1 });

        // Dynamic rising flood water
        var deepWater = this.add.rectangle(GAME_WIDTH / 2, GAME_HEIGHT - 15, GAME_WIDTH, 48, 0x0B3C5D, 0.75);
        var waterTop  = this.add.rectangle(GAME_WIDTH / 2, GAME_HEIGHT - 25, GAME_WIDTH, 20, 0x1D2731, 0.55);
        this.tweens.add({ targets: deepWater, x: deepWater.x + 10, duration: 1600, yoyo: true, repeat: -1, ease: 'Sine.easeInOut' });
        this.tweens.add({ targets: waterTop,  x: waterTop.x - 8,  duration: 1200, yoyo: true, repeat: -1, ease: 'Sine.easeInOut' });

        // Water level actively rises during scene
        this.tweens.add({ targets: [deepWater, waterTop], y: '-=12', duration: 4500, ease: 'Power1' });

        // Continuous rain splash ripples on rising flood water surface
        this.addWaterRipples(GAME_HEIGHT - 22, 6);

        this.addGroundTiles('ground_tile_mud', 0.5);

        // Fallen cell tower with multi-stage structural buckling & realistic physics
        var towerContainer = this.add.container(210, GAME_HEIGHT - 25);
        var tower = this.add.image(0, -75, 'cell_tower').setDisplaySize(40, 150).setOrigin(0.5, 0.5);
        var beacon = this.add.circle(0, -148, 5, 0xE74C3C, 0.95);
        var beaconGlow = this.add.circle(0, -148, 12, 0xE74C3C, 0.4);
        var beaconTween = this.tweens.add({ targets: [beacon, beaconGlow], alpha: { from: 1, to: 0.2 }, duration: 280, yoyo: true, repeat: -1 });
        towerContainer.add([tower, beaconGlow, beacon]);

        // Stage 1: High wind strain & structural buckling groan (t = 800ms)
        this.time.delayedCall(800, () => {
            this.tweens.add({ targets: towerContainer, angle: 12, duration: 600, ease: 'Sine.easeInOut' });
            // High-voltage transformer electrical spark shower at base
            for (var s = 0; s < 8; s++) {
                var spark = this.add.circle(210 + Phaser.Math.Between(-8, 8), GAME_HEIGHT - 35, 2.5, 0xF1C40F, 0.9);
                this.tweens.add({ targets: spark, x: spark.x + Phaser.Math.Between(-25, 25), y: spark.y + Phaser.Math.Between(-15, 15), alpha: 0, duration: 300, onComplete: () => spark.destroy() });
            }
            soundManager.playSpark();
        });

        // Stage 2: Structural snap, accelerated freefall & violent impact (t = 1500ms)
        this.time.delayedCall(1500, () => {
            this.tweens.add({
                targets: towerContainer,
                angle: 84,
                y: GAME_HEIGHT - 18,
                duration: 650,
                ease: 'Power3.easeIn',
                onComplete: () => {
                    // Violent impact camera shake & metallic crash thunder
                    this.cameras.main.shake(450, 0.022);
                    soundManager.playThunder();
                    soundManager.playSpark();

                    // Massive water splashdown spray particles
                    for (var d = 0; d < 24; d++) {
                        var splash = this.add.circle(
                            330 + Phaser.Math.Between(-30, 30),
                            GAME_HEIGHT - 22,
                            Phaser.Math.Between(3, 7),
                            0x85C1E9, 0.85
                        );
                        var ang = Phaser.Math.FloatBetween(-Math.PI * 0.85, -Math.PI * 0.15);
                        var spd = Phaser.Math.Between(40, 110);
                        this.tweens.add({
                            targets: splash,
                            x: splash.x + Math.cos(ang) * spd,
                            y: splash.y + Math.sin(ang) * spd + 30,
                            alpha: 0,
                            duration: 550,
                            ease: 'Power2',
                            onComplete: () => splash.destroy()
                        });
                    }

                    // Water impact ripple shockwaves
                    for (var r = 0; r < 3; r++) {
                        var ripple = this.add.circle(330, GAME_HEIGHT - 18, 8, 0x85C1E9, 0).setStrokeStyle(2, 0x85C1E9, 0.8);
                        this.tweens.add({
                            targets: ripple,
                            scaleX: { from: 1, to: 5 },
                            scaleY: { from: 1, to: 2.2 },
                            alpha: { from: 0.8, to: 0 },
                            duration: 600,
                            delay: r * 120,
                            onComplete: () => ripple.destroy()
                        });
                    }

                    // Ground impact dust shockwave
                    for (var dp = 0; dp < 16; dp++) {
                        var dust = this.add.circle(330 + Phaser.Math.Between(-35, 35), GAME_HEIGHT - 20, Phaser.Math.Between(4, 9), 0xBDC3C7, 0.7);
                        var dustAng = Phaser.Math.FloatBetween(-Math.PI, 0);
                        var dustSpd = Phaser.Math.Between(25, 85);
                        this.tweens.add({
                            targets: dust,
                            x: dust.x + Math.cos(dustAng) * dustSpd,
                            y: dust.y + Math.sin(dustAng) * dustSpd - 12,
                            scaleX: 2.2, scaleY: 1.8,
                            alpha: 0,
                            duration: 650,
                            ease: 'Cubic.easeOut',
                            onComplete: () => dust.destroy()
                        });
                    }

                    // Aviation beacon violently shorts out and dies
                    beaconTween.stop();
                    beaconGlow.destroy();
                    beacon.setFillStyle(0x333333);
                }
            });
        });

        // Characters stranded in flood with phones — shivering & no signal
        var e1 = this.add.image(150, GAME_HEIGHT - 75, 'elderly').setDisplaySize(32, 48);
        var v1 = this.add.image(400, GAME_HEIGHT - 75, 'villager').setDisplaySize(32, 48);
        var v2 = this.add.image(620, GAME_HEIGHT - 75, 'villager').setDisplaySize(32, 48);
        this.villagers = { elderly: e1, lola: e1, Lola: e1, Villager: v1, villager: v1, villager2: v2 };

        // Little pet dog stranded on rooftop with cold shivering
        var roofDog = this.addAspinDog(670, GAME_HEIGHT - 74);
        this.tweens.add({ targets: roofDog, x: '+=1.5', duration: 60, yoyo: true, repeat: -1 });

        [{ x: 150, v: e1 }, { x: 400, v: v1 }, { x: 620, v: v2 }].forEach((item, i) => {
            this.add.image(item.x + 20, GAME_HEIGHT - 95, 'phone').setDisplaySize(18, 30);
            
            // Pulsing failed radio wave rings
            for (var w = 0; w < 2; w++) {
                var sigRing = this.add.circle(item.x + 20, GAME_HEIGHT - 95, 8, 0xE74C3C, 0).setStrokeStyle(1.5, 0xE74C3C, 0.7);
                this.tweens.add({
                    targets: sigRing,
                    scaleX: { from: 1, to: 3 },
                    scaleY: { from: 1, to: 3 },
                    alpha: { from: 0.7, to: 0 },
                    duration: 1400,
                    delay: i * 300 + w * 700,
                    repeat: -1
                });
            }

            this.add.text(item.x + 20, GAME_HEIGHT - 110, '✕', { fontSize: '12px', color: '#E74C3C' }).setOrigin(0.5);
            var noSig = this.add.text(item.x, GAME_HEIGHT - 135, 'NO SIGNAL', {
                fontSize: '13px', fontFamily: "'Press Start 2P', monospace", color: '#E74C3C',
                backgroundColor: '#000000dd', padding: { x: 6, y: 3 }
            }).setOrigin(0.5);
            this.tweens.add({ targets: noSig, alpha: { from: 1, to: 0.25 }, duration: 700, yoyo: true, repeat: -1, delay: i * 200 });
            // Cold shivering tremble
            this.tweens.add({ targets: item.v, x: item.v.x + 1.5, duration: 55, yoyo: true, repeat: -1, delay: i * 60 });
        });

        // Title
        this.add.text(GAME_WIDTH / 2, 30, 'COMMUNICATION BLACKOUT', { fontSize: '20px', fontFamily: "'Press Start 2P', monospace", color: '#E74C3C', fontStyle: 'bold' }).setOrigin(0.5);
        this.add.text(GAME_WIDTH / 2, 60, 'When towers fall, communication dies', { fontSize: '16px', fontFamily: "'Share Tech Mono', monospace", color: '#BDC3C7' }).setOrigin(0.5);

        this.time.delayedCall(1000, () => soundManager.playDistress());
        this.time.delayedCall(3200, () => soundManager.playDistress());

        // Dialogue sequence (Classic Paper White Comic: overhead above shivering villagers & NO SIGNAL tags)
        playDialogue(this, 'scene3', speaker => {
            var v = this.villagers[speaker] || v1;
            return { x: v.x, y: 330, charX: v.x, charY: 385, width: 220 };
        });

        this.transitionTo('Scene4ResQPlugIntro', 14000);
    }
}

// ============================================================
// SCENE 4: ResQPlug Introduction
// ============================================================
class Scene4ResQPlugIntro extends SceneBase {
    constructor() { super('Scene4ResQPlugIntro'); }

    create() {
        updateProgressBar(3);
        this.cameras.main.fadeIn(600);
        soundManager.crossfadeToMusic('hope');

        this.add.image(GAME_WIDTH / 2, GAME_HEIGHT / 2, 'storm_bg').setAlpha(0.8);

        // Antistatic disaster triage workbench mat surface
        this.add.rectangle(GAME_WIDTH / 2, GAME_HEIGHT / 2 + 35, 780, 360, 0x0A121F, 0.88).setStrokeStyle(1.5, 0x00FF88, 0.35);

        // Tech holographic floor grid lines
        var grid = this.add.graphics();
        grid.lineStyle(1, 0x00FF88, 0.15);
        for (var gx = 100; gx < GAME_WIDTH - 100; gx += 40) {
            grid.beginPath(); grid.moveTo(gx, 100); grid.lineTo(gx, GAME_HEIGHT - 60); grid.strokePath();
        }
        for (var gy = 100; gy < GAME_HEIGHT - 60; gy += 30) {
            grid.beginPath(); grid.moveTo(100, gy); grid.lineTo(GAME_WIDTH - 100, gy); grid.strokePath();
        }

        // Phone (centered, vertical)
        var phoneX = GAME_WIDTH / 2;
        var phoneY = GAME_HEIGHT / 2 + 40;
        this.add.image(phoneX, phoneY, 'phone').setDisplaySize(120, 200);

        // ResQPlug dongle — vertical orientation (rotated 90°), rises from below to plug into USB-C port
        var phoneBottomY   = phoneY + 100;         // bottom edge of the 200px-tall phone
        var dongleConnectY = phoneBottomY + 38;    // final rest position once fully plugged in

        this.resqplug = this.add.image(phoneX, phoneBottomY + 180, 'resqplug')
            .setDisplaySize(144, 72)
            .setAngle(90)                          // rotated 90° → tall vertical dongle
            .setAlpha(0);

        // USB-C port indicator on phone bottom edge
        var portMark = this.add.rectangle(phoneX, phoneBottomY - 2, 18, 5, 0x00FF88, 0)
            .setStrokeStyle(1, 0x888888, 0.6);

        // Cable graphics — drawn from port downward to meet the dongle
        var cableGraphics = this.add.graphics();
        var cableProgress = { t: 0 };

        // Sequence: port lights up → cable extends down → dongle slides up to connect
        this.time.delayedCall(800, () => {
            // 1. Light up the port
            this.tweens.add({ targets: portMark, fillAlpha: 0.7, duration: 300 });

            // 2. Cable grows downward from port
            this.tweens.add({
                targets: cableProgress,
                t: 1,
                duration: 480,
                ease: 'Linear',
                onUpdate: () => {
                    cableGraphics.clear();
                    cableGraphics.lineStyle(5, 0xCCCCCC, 0.85);
                    cableGraphics.beginPath();
                    cableGraphics.moveTo(phoneX, phoneBottomY);
                    cableGraphics.lineTo(phoneX, phoneBottomY + cableProgress.t * 95);
                    cableGraphics.strokePath();
                },
                onComplete: () => {
                    // 3. Dongle becomes visible and slides up to meet the cable
                    this.resqplug.setAlpha(1);
                    this.tweens.add({
                        targets: this.resqplug,
                        y: dongleConnectY,
                        duration: 480,
                        ease: 'Power2.easeOut',
                        onComplete: () => {
                            soundManager.playSpark();

                            // Finalize cable — draw it from port to top of dongle
                            cableGraphics.clear();
                            cableGraphics.lineStyle(5, 0xCCCCCC, 0.85);
                            cableGraphics.beginPath();
                            cableGraphics.moveTo(phoneX, phoneBottomY);
                            cableGraphics.lineTo(phoneX, dongleConnectY - 38);
                            cableGraphics.strokePath();

                            // Port turns green to confirm connection with recoil bounce
                            this.tweens.add({ targets: portMark, fillAlpha: 0, strokeAlpha: 0, duration: 100 });
                            var portGlow = this.add.rectangle(phoneX, phoneBottomY - 2, 22, 7, 0x00FF88, 0.9);
                            this.tweens.add({ targets: portGlow, alpha: { from: 0.9, to: 0.3 }, duration: 400, yoyo: true, repeat: -1 });

                            // Expanding dual-stage connection shockwave ring
                            var shockwave = this.add.circle(phoneX, dongleConnectY - 38, 8, 0x00FF88, 0).setStrokeStyle(2.5, 0x00FF88, 0.9);
                            this.tweens.add({ targets: shockwave, scaleX: 3.5, scaleY: 3.5, alpha: 0, duration: 450, onComplete: () => shockwave.destroy() });

                            // Phone screen power surge — screen turns vibrant cyan with waveform
                            var screenSurge = this.add.rectangle(phoneX, phoneY - 10, 100, 140, 0x00FF88, 0.4);
                            this.tweens.add({ targets: screenSurge, alpha: 0, duration: 500 });
                            var screenGlow = this.add.rectangle(phoneX, phoneY - 10, 106, 146, 0x00FFFF, 0).setStrokeStyle(2, 0x00FFFF, 0.85);
                            this.tweens.add({ targets: screenGlow, alpha: { from: 0.85, to: 0.15 }, duration: 600, yoyo: true, repeat: -1 });

                            // Spark burst at connection point
                            for (var s = 0; s < 12; s++) {
                                var spark = this.add.circle(phoneX, dongleConnectY - 38, 3.5, Math.random() > 0.3 ? 0x00FF88 : 0xF1C40F, 0.95);
                                var ang   = (s / 12) * Math.PI * 2;
                                this.tweens.add({
                                    targets: spark,
                                    x: spark.x + Math.cos(ang) * 36,
                                    y: spark.y + Math.sin(ang) * 36,
                                    alpha: 0, scaleX: 0, scaleY: 0,
                                    duration: 380, ease: 'Power2'
                                });
                            }
                        }
                    });
                }
            });
        });

        // Step-by-step labels (typewriter feel via delayed calls)
        var steps = [
            { text: '1. Plug in ResQPlug via USB-C', delay: 2000, color: '#FFFFFF' },
            { text: '2. App auto-detects dongle',    delay: 4200, color: '#00FF88' },
            { text: '3. LoRa mesh ready!',           delay: 6400, color: '#F1C40F' }
        ];
        steps.forEach(step => {
            var lbl = this.add.text(GAME_WIDTH / 2 + 90, 0, step.text, {
                fontSize: '13px', fontFamily: "'Share Tech Mono', monospace", color: step.color,
                backgroundColor: '#000000dd', padding: { x: 8, y: 4 }
            }).setAlpha(0);
            this.time.delayedCall(step.delay, () => {
                lbl.y = GAME_HEIGHT / 2 + (steps.indexOf(step) * 28) - 20;
                this.tweens.add({ targets: lbl, alpha: 1, duration: 350 });
            });
        });

        // Signal rings
        this.time.delayedCall(3200, () => {
            for (var i = 0; i < 3; i++) {
                var sig = this.add.image(phoneX, phoneY + 50, 'signal').setDisplaySize(64, 64).setAlpha(0);
                this.tweens.add({ targets: sig, alpha: { from: 0.8, to: 0 }, scaleX: { from: 0.5, to: 3.5 }, scaleY: { from: 0.5, to: 3.5 }, duration: 2200, delay: i * 550, repeat: -1 });
            }
        });

        // Mock Android notification banner
        this.time.delayedCall(2200, () => {
            var notif = this.add.container(GAME_WIDTH / 2, 30).setAlpha(0);
            var bg    = this.add.rectangle(0, 0, 380, 36, 0x2ECC71, 0.95).setStrokeStyle(2, 0x27AE60);
            var icon  = this.add.circle(-170, 0, 10, 0xFFFFFF, 0.9);
            var msg   = this.add.text(-155, 0, 'ResQPlug connected — LoRa active', {
                fontSize: '14px', fontFamily: "'Share Tech Mono', monospace", color: '#1a1a2e', fontStyle: 'bold'
            }).setOrigin(0, 0.5);
            notif.add([bg, icon, msg]);
            this.tweens.add({ targets: notif, alpha: 1, y: 50, duration: 400, ease: 'Back.easeOut' });
            this.time.delayedCall(2500, () => this.tweens.add({ targets: notif, alpha: 0, duration: 400 }));
        });

        // Feature callouts
        var features = [
            { text: 'USB-C OTG', x: 200, y: 150 },
            { text: 'LoRa 433MHz', x: 200, y: 178 },
            { text: 'ESP32 MCU',  x: 200, y: 206 }
        ];
        features.forEach((f, i) => {
            var txt = this.add.text(f.x, f.y, f.text, {
                fontSize: '13px', fontFamily: "'Share Tech Mono', monospace", color: '#00FF88',
                backgroundColor: '#000000cc', padding: { x: 8, y: 4 }
            }).setAlpha(0);
            this.tweens.add({ targets: txt, alpha: 1, duration: 500, delay: 2400 + i * 280 });
        });

        // Narrator HUD panel for ResQPlug technology explanation (sequenced before character dialogue)
        this.time.delayedCall(500, () => {
            if (typeof showNarratorHUD === 'function') {
                showNarratorHUD(this, 'ResQPlug Protocol', 'USB-OTG device converts any smartphone into an off-grid LoRa communicator without configuration.', 4600);
            }
        });

        // Titles
        this.add.text(GAME_WIDTH / 2, 30, 'THE SOLUTION', { fontSize: '22px', fontFamily: "'Press Start 2P', monospace", color: '#2ECC71', fontStyle: 'bold' }).setOrigin(0.5);
        this.add.text(GAME_WIDTH / 2, 65, 'One Plug. Zero Configuration.', { fontSize: '18px', fontFamily: "'Share Tech Mono', monospace", color: '#FFFFFF' }).setOrigin(0.5);

        var tech = this.add.image(GAME_WIDTH / 2 + 200, GAME_HEIGHT / 2 + 100, 'tech_volunteer').setDisplaySize(48, 72);
        this.villagers = { tech: tech };
        // Dialogue sequence (Classic Paper White Comic: elevated upper-right zone at y=175, 50px above Step 1)
        playDialogue(this, 'scene4', () => ({ x: 750, y: 175, charX: 680, charY: 334, width: 210 }));

        this.transitionTo('Scene4_5BeforeAfter', 13500);
    }
}

// ============================================================
// SCENE 4.5: Before / After Comparison
// ============================================================
class Scene4_5BeforeAfter extends SceneBase {
    constructor() { super('Scene4_5BeforeAfter'); }

    create() {
        updateProgressBar(4);
        this.cameras.main.fadeIn(600);
        if (soundManager.currentMusic !== 'hope') soundManager.crossfadeToMusic('hope');

        this.add.text(GAME_WIDTH / 2, 30, 'BEFORE vs AFTER', { fontSize: '22px', fontFamily: "'Press Start 2P', monospace", color: '#FFFFFF', fontStyle: 'bold' }).setOrigin(0.5);

        // Left — BEFORE
        this.add.rectangle(GAME_WIDTH / 4, GAME_HEIGHT / 2 + 25, GAME_WIDTH / 2 - 10, GAME_HEIGHT - 80, 0x1a1a2e, 0.9);
        var beforeBorder = this.add.rectangle(GAME_WIDTH / 4, GAME_HEIGHT / 2 + 25, GAME_WIDTH / 2 - 10, GAME_HEIGHT - 80).setStrokeStyle(3, 0xE74C3C);
        this.tweens.add({ targets: beforeBorder, strokeAlpha: { from: 1, to: 0.4 }, duration: 600, yoyo: true, repeat: -1 });
        this.add.text(GAME_WIDTH / 4, 70, 'BEFORE', { fontSize: '20px', fontFamily: "'Press Start 2P', monospace", color: '#E74C3C', fontStyle: 'bold' }).setOrigin(0.5);

        // Bleak rain streaks across the gloomy BEFORE panel
        for (var r = 0; r < 8; r++) {
            var drop = this.add.rectangle(GAME_WIDTH / 4 + Phaser.Math.Between(-160, 160), GAME_HEIGHT / 2 + Phaser.Math.Between(-140, 140), 1.5, 9, 0x85C1E9, 0.4);
            this.tweens.add({ targets: drop, y: '+=100', alpha: 0, duration: 320, repeat: -1, delay: r * 80 });
        }

        var b1 = this.add.image(GAME_WIDTH / 4 - 40, GAME_HEIGHT / 2 + 20, 'villager').setDisplaySize(28, 42).setTint(0x666666);
        var b2 = this.add.image(GAME_WIDTH / 4 + 40, GAME_HEIGHT / 2 + 20, 'elderly').setDisplaySize(28, 42).setTint(0x666666);
        this.tweens.add({ targets: [b1, b2], angle: { from: -3, to: 3 }, duration: 500, yoyo: true, repeat: -1 });

        this.add.image(GAME_WIDTH / 4, GAME_HEIGHT / 2 + 80, 'phone').setDisplaySize(16, 26);
        this.add.text(GAME_WIDTH / 4, GAME_HEIGHT / 2 + 106, 'NO SIGNAL', {
            fontSize: '13px', fontFamily: "'Press Start 2P', monospace", color: '#E74C3C',
            backgroundColor: '#000000dd', padding: { x: 6, y: 3 }
        }).setOrigin(0.5);

        ['Isolated', 'No Communication', 'Help Cannot Arrive'].forEach((t, i) => {
            this.add.text(GAME_WIDTH / 4, GAME_HEIGHT / 2 + 130 + i * 22, '— ' + t, {
                fontSize: '14px', fontFamily: "'Share Tech Mono', monospace", color: '#E74C3C'
            }).setOrigin(0.5);
        });

        // Right — AFTER
        this.add.rectangle(3 * GAME_WIDTH / 4, GAME_HEIGHT / 2 + 25, GAME_WIDTH / 2 - 10, GAME_HEIGHT - 80, 0x1a3d1a, 0.9);
        var afterBorder = this.add.rectangle(3 * GAME_WIDTH / 4, GAME_HEIGHT / 2 + 25, GAME_WIDTH / 2 - 10, GAME_HEIGHT - 80).setStrokeStyle(3, 0x2ECC71);
        this.tweens.add({ targets: afterBorder, strokeAlpha: { from: 1, to: 0.5 }, duration: 600, yoyo: true, repeat: -1 });
        this.add.text(3 * GAME_WIDTH / 4, 70, 'AFTER', { fontSize: '20px', fontFamily: "'Press Start 2P', monospace", color: '#2ECC71', fontStyle: 'bold' }).setOrigin(0.5);

        // Pulsing green connection halos behind characters
        [3 * GAME_WIDTH / 4 - 40, 3 * GAME_WIDTH / 4 + 40].forEach((hx, i) => {
            var halo = this.add.circle(hx, GAME_HEIGHT / 2 + 20, 22, 0x00FF88, 0.25);
            this.tweens.add({ targets: halo, scaleX: { from: 0.9, to: 1.4 }, scaleY: { from: 0.9, to: 1.4 }, alpha: { from: 0.35, to: 0 }, duration: 1200, delay: i * 300, repeat: -1 });
        });

        var a1 = this.add.image(3 * GAME_WIDTH / 4 - 40, GAME_HEIGHT / 2 + 20, 'villager').setDisplaySize(28, 42);
        var a2 = this.add.image(3 * GAME_WIDTH / 4 + 40, GAME_HEIGHT / 2 + 20, 'responder').setDisplaySize(28, 42);
        this.tweens.add({ targets: [a1, a2], y: '-=4', duration: 450, yoyo: true, repeat: -1, ease: 'Sine.easeInOut' });

        this.add.image(3 * GAME_WIDTH / 4, GAME_HEIGHT / 2 + 80, 'resqplug').setDisplaySize(36, 18);
        this.add.text(3 * GAME_WIDTH / 4, GAME_HEIGHT / 2 + 106, 'CONNECTED!', {
            fontSize: '13px', fontFamily: "'Press Start 2P', monospace", color: '#2ECC71',
            backgroundColor: '#000000dd', padding: { x: 6, y: 3 }
        }).setOrigin(0.5);

        ['Connected', 'Mesh Network Active', 'Rescue Coordinated'].forEach((t, i) => {
            this.add.text(3 * GAME_WIDTH / 4, GAME_HEIGHT / 2 + 130 + i * 22, '+ ' + t, {
                fontSize: '14px', fontFamily: "'Share Tech Mono', monospace", color: '#2ECC71'
            }).setOrigin(0.5);
        });

        // Center animated neon divider
        var divider = this.add.rectangle(GAME_WIDTH / 2, GAME_HEIGHT / 2 + 25, 4, GAME_HEIGHT - 80, 0xF1C40F, 0.9);
        this.tweens.add({ targets: divider, alpha: { from: 0.9, to: 0.4 }, duration: 400, yoyo: true, repeat: -1 });

        // Arrow
        var arrow = this.add.text(GAME_WIDTH / 2, GAME_HEIGHT / 2 + 25, '>>>', { fontSize: '24px', fontFamily: "'Press Start 2P', monospace", color: '#F1C40F', fontStyle: 'bold' }).setOrigin(0.5);
        this.tweens.add({ targets: arrow, alpha: { from: 1, to: 0.2 }, duration: 450, yoyo: true, repeat: -1 });

        soundManager.playSuccess();
        this.transitionTo('Scene5MeshNetwork', 13000);
    }
}

// ============================================================
// SCENE 5: Mesh Network Forms
// ============================================================
class Scene5MeshNetwork extends SceneBase {
    constructor() { super('Scene5MeshNetwork'); }

    create() {
        updateProgressBar(5);
        this.cameras.main.fadeIn(600);
        if (soundManager.currentMusic !== 'hope') soundManager.crossfadeToMusic('hope');

        this.add.image(GAME_WIDTH / 2, GAME_HEIGHT / 2, 'storm_bg').setAlpha(0.7);

        // Topographic island / barangay map background with terrain elevation shading
        var mapGfx = this.add.graphics();
        // Outer lowland terrain
        mapGfx.fillStyle(0x131E2A, 0.85);
        mapGfx.fillRoundedRect(40, 90, GAME_WIDTH - 80, GAME_HEIGHT - 170, 16);
        // Mid-elevation highland terrain contour
        mapGfx.fillStyle(0x1A2B3C, 0.85);
        mapGfx.fillRoundedRect(90, 120, GAME_WIDTH - 180, GAME_HEIGHT - 230, 20);
        // Ridge crest elevation contour
        mapGfx.fillStyle(0x233B52, 0.85);
        mapGfx.fillRoundedRect(160, 150, GAME_WIDTH - 320, GAME_HEIGHT - 290, 24);

        mapGfx.lineStyle(2, 0x27AE60, 0.45);
        mapGfx.strokeRoundedRect(40, 90, GAME_WIDTH - 80, GAME_HEIGHT - 170, 16);

        // Animated coastal perimeter wave crests
        var coastWave = this.add.rectangle(GAME_WIDTH / 2, GAME_HEIGHT / 2 + 5, GAME_WIDTH - 76, GAME_HEIGHT - 166).setStrokeStyle(2, 0x00FFFF, 0.35);
        this.tweens.add({ targets: coastWave, strokeAlpha: { from: 0.45, to: 0.1 }, scaleX: 1.01, scaleY: 1.01, duration: 1400, yoyo: true, repeat: -1 });

        // River curve flowing across the island
        mapGfx.lineStyle(8, 0x1A5276, 0.5);
        mapGfx.beginPath();
        mapGfx.moveTo(80, 120);
        for (var i = 1; i <= 10; i++) {
            var t = i / 10, it = 1 - t;
            mapGfx.lineTo(it * it * 80 + 2 * it * t * 400 + t * t * 480, it * it * 120 + 2 * it * t * 240 + t * t * 420);
        }
        mapGfx.strokePath();

        // Secondary tributary
        mapGfx.lineStyle(4, 0x1A5276, 0.4);
        mapGfx.beginPath();
        mapGfx.moveTo(400, 240);
        for (var i = 1; i <= 10; i++) {
            var t = i / 10, it = 1 - t;
            mapGfx.lineTo(it * it * 400 + 2 * it * t * 700 + t * t * 880, it * it * 240 + 2 * it * t * 260 + t * t * 220);
        }
        mapGfx.strokePath();

        // Top-Right Live Hop Counter HUD Terminal Card
        var hopHudCard = this.add.container(GAME_WIDTH - 120, 36);
        var hopHudBg = this.add.rectangle(0, 0, 190, 36, 0x0A0F1D, 0.92).setStrokeStyle(1.8, 0x00FF88, 0.85);
        var hopHudLabel = this.add.text(0, 0, 'HOP COUNT: 0', {
            fontSize: '12px',
            fontFamily: "'Press Start 2P', monospace",
            color: '#00FF88',
            fontStyle: 'bold'
        }).setOrigin(0.5);
        hopHudCard.add([hopHudBg, hopHudLabel]);

        // Node definitions — DRRMC node included with live RSSI signal telemetry
        var nodePositions = [
            { x: 150, y: 340, label: 'Barangay Hall', rssi: '-68 dBm' },
            { x: 380, y: 270, label: 'Evac Center',   rssi: '-74 dBm' },
            { x: 680, y: 340, label: 'DRRMC',         rssi: '-82 dBm' },
            { x: 250, y: 190, label: 'Family A',      rssi: '-88 dBm' },
            { x: 550, y: 170, label: 'Family B',      rssi: '-91 dBm' },
            { x: 820, y: 210, label: 'Responder',     rssi: '-85 dBm' }
        ];

        var pairs = [[0,1],[1,2],[0,3],[3,4],[4,5],[1,4],[2,5]];

        // Draw mesh connection lines
        var gfx = this.add.graphics();
        gfx.lineStyle(1.5, 0x00FF88, 0.35);
        pairs.forEach(pair => {
            var s = nodePositions[pair[0]], e = nodePositions[pair[1]];
            gfx.beginPath(); gfx.moveTo(s.x, s.y); gfx.lineTo(e.x, e.y); gfx.strokePath();
        });

        // Active Routing Path Vectors (Transmitter -> Relay 1 -> Relay 2 -> DRRMC)
        var routeGfx = this.add.graphics();
        routeGfx.lineStyle(3.5, 0x00FF88, 0.85);
        routeGfx.beginPath();
        routeGfx.moveTo(250, 190);
        routeGfx.lineTo(380, 270);
        routeGfx.lineTo(680, 340);
        routeGfx.lineTo(820, 210);
        routeGfx.strokePath();
        this.tweens.add({ targets: routeGfx, alpha: { from: 0.95, to: 0.25 }, duration: 600, yoyo: true, repeat: -1 });

        // 360-degree green radar scanner sweep
        var radarBeam = this.add.triangle(GAME_WIDTH / 2, GAME_HEIGHT / 2 + 10, 0, 0, 360, -110, 360, 110, 0x00FF88, 0.08);
        this.tweens.add({ targets: radarBeam, angle: 360, duration: 6500, repeat: -1, ease: 'Linear' });

        // Nodes with pulsing LoRa radio waves
        this.villagers = {};
        nodePositions.forEach((pos, i) => {
            var nodeCircle = this.add.circle(pos.x, pos.y, 22, 0x2ECC71, 0.9).setStrokeStyle(2, 0x00FF88, 0.8);
            this.add.image(pos.x, pos.y, 'resqplug').setDisplaySize(32, 16);

            // Label background pill
            var labelBg = this.add.rectangle(pos.x, pos.y + 36, pos.label.length * 8 + 18, 22, 0x000000, 0.85).setStrokeStyle(1, 0x00FF88, 0.6);
            this.add.text(pos.x, pos.y + 36, pos.label, {
                fontSize: '13px', fontFamily: "'Share Tech Mono', monospace", color: '#FFFFFF', fontStyle: 'bold'
            }).setOrigin(0.5);

            // Floating telemetry and live RSSI signal telemetry badges
            var telem = this.add.text(pos.x, pos.y - 30, '⚡ 98%', {
                fontSize: '12px', fontFamily: "'VT323', monospace", color: '#00FF88', backgroundColor: '#000000cc', padding: { x: 5, y: 2 }
            }).setOrigin(0.5);
            var rssiBadge = this.add.text(pos.x, pos.y - 48, pos.rssi, {
                fontSize: '12px', fontFamily: "'VT323', monospace", color: '#00FFFF', backgroundColor: '#000000dd', padding: { x: 4, y: 1 }
            }).setOrigin(0.5);
            this.tweens.add({ targets: [telem, rssiBadge], y: '-=3', duration: 800, yoyo: true, repeat: -1, ease: 'Sine.easeInOut' });

            this.time.delayedCall(800 + i * 400, () => soundManager.playSignalBeep());

            // Radiating LoRa coverage wave rings
            for (var r = 0; r < 3; r++) {
                var ring = this.add.circle(pos.x, pos.y, 20, 0x00FF88, 0).setStrokeStyle(1.5, 0x00FF88, 0.6);
                this.tweens.add({ targets: ring, scaleX: { from: 1, to: 4.5 }, scaleY: { from: 1, to: 4.5 }, alpha: { from: 0.6, to: 0 }, duration: 2500, delay: i * 400 + r * 600, repeat: -1, repeatDelay: 400 });
            }

            // Node glow pulse
            this.tweens.add({ targets: nodeCircle, alpha: { from: 0.9, to: 0.5 }, scaleX: { from: 1, to: 1.15 }, scaleY: { from: 1, to: 1.15 }, duration: 1200, yoyo: true, repeat: -1, ease: 'Sine.easeInOut', delay: i * 200 });
        });

        // Hop distance tags
        var hopDistances = [
            { x: 265, y: 305, txt: '2.1 km' },
            { x: 530, y: 305, txt: '2.8 km' },
            { x: 200, y: 265, txt: '1.4 km' },
            { x: 400, y: 180, txt: '3.0 km' }
        ];
        hopDistances.forEach((d, i) => {
            var tag = this.add.text(d.x, d.y, d.txt, {
                fontSize: '12px', fontFamily: "'VT323', monospace", color: '#00FF88', backgroundColor: '#000000dd', padding: { x: 5, y: 2 }
            }).setOrigin(0.5).setAlpha(0);
            this.tweens.add({ targets: tag, alpha: 0.9, duration: 400, delay: 1200 + i * 300 });
        });

        // Animated packet hops
        var hopCounter = { hops: 0 };
        var hopText = this.add.text(GAME_WIDTH / 2, GAME_HEIGHT - 28, 'Total Relay Hops: 0', {
            fontSize: '14px', fontFamily: "'Share Tech Mono', monospace", color: '#00FF88',
            backgroundColor: '#000000aa', padding: { x: 10, y: 5 }
        }).setOrigin(0.5);

        pairs.forEach((pair, i) => {
            var s = nodePositions[pair[0]], e = nodePositions[pair[1]];
            var packetGlow = this.add.circle(s.x, s.y, 9, 0x00FF88, 0.35);
            var packet     = this.add.circle(s.x, s.y, 4, 0x00FF88, 0.95);

            this.tweens.add({ targets: packetGlow, x: e.x, y: e.y, duration: 2200, delay: i * 500, repeat: -1, repeatDelay: 800, onRepeat: () => { packetGlow.setPosition(s.x, s.y); packetGlow.setAlpha(0.35); } });
            this.tweens.add({
                targets: packet, x: e.x, y: e.y, duration: 2200, delay: i * 500, repeat: -1, repeatDelay: 800,
                onRepeat: () => {
                    packet.setPosition(s.x, s.y);
                    hopCounter.hops++;
                    hopText.setText('Total Relay Hops: ' + hopCounter.hops);
                }
            });
            this.tweens.add({ targets: [packet, packetGlow], scaleX: { from: 1, to: 1.5 }, scaleY: { from: 1, to: 1.5 }, alpha: { from: 0.95, to: 0.4 }, duration: 600, yoyo: true, repeat: -1 });
        });

        // Primary Multi-Hop Mission Packet with Synchronized Hop Increment & Audio Beeps
        var primaryGlow = this.add.circle(250, 190, 12, 0x00FF88, 0.45);
        var primaryPkt  = this.add.circle(250, 190, 6, 0xFFFFFF, 0.95);
        var hopSeq = [
            { x: 380, y: 270, hop: 1, label: 'HOP COUNT: 1' },
            { x: 680, y: 340, hop: 2, label: 'HOP COUNT: 2' },
            { x: 820, y: 210, hop: 3, label: 'HOP COUNT: 3 (DELIVERED)' }
        ];

        var triggerHopFlash = (label) => {
            hopHudLabel.setText(label);
            hopHudBg.setFillStyle(0x00FF88, 0.6);
            this.tweens.add({ targets: hopHudBg, fillAlpha: 0.92, duration: 400, onComplete: () => hopHudBg.setFillStyle(0x0A0F1D, 0.92) });
            soundManager.playSignalBeep();
        };

        // Hop 1: Family A -> Evac Center (t = 1200ms)
        this.time.delayedCall(1200, () => {
            this.tweens.add({
                targets: [primaryGlow, primaryPkt],
                x: hopSeq[0].x, y: hopSeq[0].y,
                duration: 1200,
                ease: 'Power2.easeOut',
                onComplete: () => {
                    triggerHopFlash(hopSeq[0].label);

                    // Hop 2: Evac Center -> DRRMC (t = +600ms)
                    this.time.delayedCall(600, () => {
                        this.tweens.add({
                            targets: [primaryGlow, primaryPkt],
                            x: hopSeq[1].x, y: hopSeq[1].y,
                            duration: 1200,
                            ease: 'Power2.easeInOut',
                            onComplete: () => {
                                triggerHopFlash(hopSeq[1].label);

                                // Hop 3: DRRMC -> Responder (t = +600ms)
                                this.time.delayedCall(600, () => {
                                    this.tweens.add({
                                        targets: [primaryGlow, primaryPkt],
                                        x: hopSeq[2].x, y: hopSeq[2].y,
                                        duration: 1100,
                                        ease: 'Power2.easeIn',
                                        onComplete: () => {
                                            triggerHopFlash(hopSeq[2].label);
                                            soundManager.playSuccess();
                                        }
                                    });
                                });
                            }
                        });
                    });
                }
            });
        });

        // Map Legend — Styled Retro Terminal Data Panel
        var legendX = 50, legendY = 95;
        this.add.rectangle(legendX + 75, legendY + 45, 175, 90, 0x0A0F1D, 0.90).setStrokeStyle(1.8, 0x00FF88, 0.8);
        this.add.text(legendX + 12, legendY + 12, 'LEGEND', { fontSize: '13px', fontFamily: "'Press Start 2P', monospace", color: '#00FF88', fontStyle: 'bold' });
        this.add.circle(legendX + 20, legendY + 42, 7, 0x2ECC71);
        this.add.text(legendX + 34, legendY + 36, 'Node (ResQPlug)', { fontSize: '13px', fontFamily: "'Share Tech Mono', monospace", color: '#FFFFFF' });
        this.add.circle(legendX + 20, legendY + 68, 5, 0x00FF88);
        this.add.text(legendX + 34, legendY + 62, 'LoRa Packet', { fontSize: '13px', fontFamily: "'Share Tech Mono', monospace", color: '#FFFFFF' });

        // Titles
        this.add.text(GAME_WIDTH / 2, 30, 'MESH NETWORK ACTIVATED', { fontSize: '20px', fontFamily: "'Press Start 2P', monospace", color: '#00FF88', fontStyle: 'bold' }).setOrigin(0.5);
        this.add.text(GAME_WIDTH / 2, 60, 'Every Phone Becomes an Off-Grid Relay Node', { fontSize: '16px', fontFamily: "'Share Tech Mono', monospace", color: '#FFFFFF' }).setOrigin(0.5);
        this.add.text(GAME_WIDTH / 2, GAME_HEIGHT - 55, 'Nodes: 6 Active  |  Multi-Hop Mesh  |  Up to 5 km Range Per Hop', {
            fontSize: '13px', fontFamily: "'Share Tech Mono', monospace", color: '#00FF88', backgroundColor: '#000000aa', padding: { x: 10, y: 5 }
        }).setOrigin(0.5);

        // Narrator HUD panel for LoRa mesh routing explanation
        this.time.delayedCall(500, () => {
            if (typeof showNarratorHUD === 'function') {
                showNarratorHUD(this, 'Mesh Network', 'Dynamic multi-hop mesh relays emergency packets node-to-node across up to 5km hops.', 8500);
            }
        });

        this.transitionTo('Scene6PriorityMessaging', 14500);
    }
}

// ============================================================
// SCENE 6: Priority Messaging
// ============================================================
class Scene6PriorityMessaging extends SceneBase {
    constructor() { super('Scene6PriorityMessaging'); }

    create() {
        updateProgressBar(6);
        this.cameras.main.fadeIn(600);
        if (soundManager.currentMusic !== 'hope') soundManager.crossfadeToMusic('hope');
        this.add.image(GAME_WIDTH / 2, GAME_HEIGHT / 2, 'storm_bg').setAlpha(0.5);

        // Retro CRT monitor scanlines overlay (subtle 2px phosphor raster)
        var scanlines = this.add.graphics().setDepth(1);
        scanlines.fillStyle(0x000000, 0.14);
        for (var sy = 0; sy < GAME_HEIGHT; sy += 3) {
            scanlines.fillRect(0, sy, GAME_WIDTH, 1.2);
        }

        // Tactical terminal HUD brackets & buffer status tags
        var hudGfx = this.add.graphics();
        hudGfx.lineStyle(2, 0x00FF88, 0.6);
        hudGfx.beginPath(); hudGfx.moveTo(40, 70); hudGfx.lineTo(20, 70); hudGfx.lineTo(20, 110); hudGfx.strokePath();
        hudGfx.beginPath(); hudGfx.moveTo(GAME_WIDTH - 40, 70); hudGfx.lineTo(GAME_WIDTH - 20, 70); hudGfx.lineTo(GAME_WIDTH - 20, 110); hudGfx.strokePath();
        hudGfx.beginPath(); hudGfx.moveTo(40, GAME_HEIGHT - 60); hudGfx.lineTo(20, GAME_HEIGHT - 60); hudGfx.lineTo(20, GAME_HEIGHT - 100); hudGfx.strokePath();
        hudGfx.beginPath(); hudGfx.moveTo(GAME_WIDTH - 40, GAME_HEIGHT - 60); hudGfx.lineTo(GAME_WIDTH - 20, GAME_HEIGHT - 60); hudGfx.lineTo(GAME_WIDTH - 20, GAME_HEIGHT - 100); hudGfx.strokePath();

        this.add.text(32, 78, '[ QUEUE: LORA-P2P ]', { fontSize: '12px', fontFamily: "'VT323', monospace", color: '#00FF88' });
        this.add.text(GAME_WIDTH - 180, 78, '[ BUFFER: 3/16 FIFO ]', { fontSize: '12px', fontFamily: "'VT323', monospace", color: '#00FFFF' });

        this.add.text(GAME_WIDTH / 2, 30, 'PRIORITY MESSAGE QUEUING', { fontSize: '20px', fontFamily: "'Press Start 2P', monospace", color: '#F39C12', fontStyle: 'bold' }).setOrigin(0.5);
        this.add.text(GAME_WIDTH / 2, 60, 'SOS > Evacuation > Status Updates', { fontSize: '16px', fontFamily: "'Share Tech Mono', monospace", color: '#FFFFFF' }).setOrigin(0.5);

        // Messages arrive scrambled, then sort into order with numeric priority weights
        var messagesData = [
            { color: 0x2ECC71, text: 'STATUS: We are safe, roof damaged',        priority: 'LOW',    weight: 'WEIGHT: 25', sortY: 290, color2: '#2ECC71' },
            { color: 0xE74C3C, text: 'SOS: Medical emergency! 3 elderly trapped!',priority: 'HIGH',   weight: 'WEIGHT: 95', sortY: 170, color2: '#E74C3C' },
            { color: 0xF39C12, text: 'EVAC: Relief supplies at evacuation center',priority: 'MEDIUM', weight: 'WEIGHT: 60', sortY: 230, color2: '#F39C12' }
        ];

        // Scrambled starting positions
        var scrambledY = [230, 290, 170];

        this.add.text(GAME_WIDTH / 2, 100, 'MESSAGE QUEUE', { fontSize: '16px', fontFamily: 'Courier New', color: '#FFFFFF', fontStyle: 'bold' }).setOrigin(0.5);

        var rectObjects = [];
        messagesData.forEach((msg, i) => {
            var startY = scrambledY[i];
            var rect = this.add.rectangle(GAME_WIDTH / 2, startY, 500, 42, msg.color, 0.3).setStrokeStyle(2, msg.color);
            var priBg = this.add.rectangle(GAME_WIDTH / 2 - 215, startY, 68, 24, msg.color);
            var priTxt = this.add.text(GAME_WIDTH / 2 - 215, startY, msg.priority, { fontSize: '12px', fontFamily: "'Press Start 2P', monospace", color: '#FFFFFF', fontStyle: 'bold' }).setOrigin(0.5);
            var weightBadge = this.add.text(GAME_WIDTH / 2 - 170, startY, '[' + msg.weight + ']', {
                fontSize: '12px', fontFamily: "'VT323', monospace", color: msg.color2, backgroundColor: '#000000ee', padding: { x: 5, y: 2 }
            }).setOrigin(0, 0.5);
            var bodyTxt = this.add.text(GAME_WIDTH / 2 - 80, startY, msg.text, { fontSize: '13px', fontFamily: "'Share Tech Mono', monospace", color: '#FFFFFF' }).setOrigin(0, 0.5);

            // Horizontal urgency progress countdown bar
            var barBg   = this.add.rectangle(GAME_WIDTH / 2, startY + 17, 490, 4, 0x1A1A2E);
            var barFill = this.add.rectangle(GAME_WIDTH / 2 - 245, startY + 17, 490, 4, msg.color).setOrigin(0, 0.5);

            rectObjects.push({ rect, priBg, priTxt, weightBadge, bodyTxt, barBg, barFill, msg });

            // All fade in at staggered times
            [rect, priBg, priTxt, weightBadge, bodyTxt, barBg, barFill].forEach(obj => obj.setAlpha(0));
            this.time.delayedCall(800 + i * 600, () => {
                this.tweens.add({ targets: [rect, priBg, priTxt, weightBadge, bodyTxt, barBg, barFill], alpha: 1, duration: 400 });
                soundManager.playMessageSent();
            });
        });

        // Priority Scanner bar — sweeps down the queue to evaluate priority tags
        this.time.delayedCall(2400, () => {
            var scanner = this.add.rectangle(GAME_WIDTH / 2, 150, 520, 3, 0x00FFFF, 0.9);
            this.tweens.add({
                targets: scanner,
                y: 310,
                duration: 1100,
                ease: 'Linear',
                onComplete: () => {
                    this.tweens.add({ targets: scanner, alpha: 0, duration: 200, onComplete: () => scanner.destroy() });
                }
            });
        });

        // Sort into priority order after 3.5s
        this.time.delayedCall(3600, () => {
            rectObjects.forEach(item => {
                this.tweens.add({ targets: [item.rect, item.priBg, item.priTxt, item.weightBadge, item.bodyTxt], y: item.msg.sortY, duration: 600, ease: 'Back.easeOut' });
                this.tweens.add({ targets: [item.barBg, item.barFill], y: item.msg.sortY + 17, duration: 600, ease: 'Back.easeOut' });
            });

            // Cascading transmission sequence: SOS (HIGH) -> EVAC (MEDIUM) -> STATUS (LOW)
            // Stage 1: SOS High Priority fast-track preemption (t = 4300ms)
            this.time.delayedCall(700, () => {
                var sosCard = rectObjects.find(o => o.msg.priority === 'HIGH');
                if (sosCard) {
                    this.tweens.add({ targets: sosCard.rect, strokeAlpha: { from: 1, to: 0.3 }, scaleX: { from: 1, to: 1.03 }, scaleY: { from: 1, to: 1.03 }, duration: 400, yoyo: true, repeat: -1 });

                    // SOS Urgency bar drains in 2.2s with glowing red aura
                    this.tweens.add({
                        targets: sosCard.barFill,
                        width: 0,
                        duration: 2200,
                        ease: 'Linear',
                        onComplete: () => {
                            soundManager.playSuccess();
                            if (txLabel) txLabel.setText('✔ DELIVERED').setColor('#00FF88');
                        }
                    });
                }

                // Streaming laser beam to the right
                var beam = this.add.rectangle(GAME_WIDTH / 2 + 280, 170, 60, 4, 0xE74C3C, 0.9);
                this.tweens.add({ targets: beam, scaleX: { from: 0.5, to: 2 }, alpha: { from: 0.9, to: 0.2 }, duration: 300, yoyo: true, repeat: -1 });

                var txLabel = this.add.text(GAME_WIDTH / 2 + 220, 170, '▶ TRANSMITTING', {
                    fontSize: '13px', fontFamily: "'Press Start 2P', monospace", color: '#E74C3C', fontStyle: 'bold',
                    backgroundColor: '#000000dd', padding: { x: 6, y: 3 }
                }).setOrigin(0, 0.5);
                this.tweens.add({ targets: txLabel, alpha: { from: 1, to: 0.2 }, duration: 400, yoyo: true, repeat: -1 });
            });

            // Stage 2: EVAC Medium Priority transmission (t = 6700ms)
            this.time.delayedCall(3100, () => {
                var evacCard = rectObjects.find(o => o.msg.priority === 'MEDIUM');
                if (evacCard) {
                    this.tweens.add({ targets: evacCard.rect, strokeAlpha: { from: 1, to: 0.4 }, duration: 300, yoyo: true, repeat: 5 });
                    this.tweens.add({
                        targets: evacCard.barFill,
                        width: 0,
                        duration: 1800,
                        ease: 'Linear',
                        onComplete: () => soundManager.playSignalBeep()
                    });
                }
            });

            // Stage 3: STATUS Low Priority transmission (t = 8700ms)
            this.time.delayedCall(5100, () => {
                var statusCard = rectObjects.find(o => o.msg.priority === 'LOW');
                if (statusCard) {
                    this.tweens.add({ targets: statusCard.rect, strokeAlpha: { from: 1, to: 0.4 }, duration: 300, yoyo: true, repeat: 4 });
                    this.tweens.add({
                        targets: statusCard.barFill,
                        width: 0,
                        duration: 1400,
                        ease: 'Linear',
                        onComplete: () => soundManager.playSignalBeep()
                    });
                }
            });
        });

        // Queue order explanation
        this.add.text(GAME_WIDTH / 2, 340, '1. SOS sends FIRST',               { fontSize: '14px', fontFamily: "'Share Tech Mono', monospace", color: '#E74C3C' }).setOrigin(0.5);
        this.add.text(GAME_WIDTH / 2, 365, '2. Evacuation sends SECOND',        { fontSize: '14px', fontFamily: "'Share Tech Mono', monospace", color: '#F39C12' }).setOrigin(0.5);
        this.add.text(GAME_WIDTH / 2, 390, '3. Status updates send LAST',       { fontSize: '14px', fontFamily: "'Share Tech Mono', monospace", color: '#2ECC71' }).setOrigin(0.5);

        // Narrator HUD panel for priority queue algorithm explanation (sequenced before dispatch dialogue)
        this.time.delayedCall(500, () => {
            if (typeof showNarratorHUD === 'function') {
                showNarratorHUD(this, 'Priority Engine', 'Autonomous queuing algorithm prioritizes life-critical SOS packets over routine traffic.', 4800);
            }
        });

        // Dialogue sequence (Classic Paper White Comic: DRRMC emergency dispatch alert)
        playDialogue(this, 'scene6', () => ({ x: GAME_WIDTH / 2, y: 435, charX: GAME_WIDTH / 2, charY: 485, width: 260 }));

        this.transitionTo('Scene7RescueCoord', 16500);
    }
}

// ============================================================
// SCENE 7: Rescue Coordination
// ============================================================
class Scene7RescueCoord extends SceneBase {
    constructor() { super('Scene7RescueCoord'); }

    create() {
        updateProgressBar(7);
        this.cameras.main.fadeIn(600);
        if (soundManager.currentMusic !== 'hope') soundManager.crossfadeToMusic('hope');

        this.add.image(GAME_WIDTH / 2, GAME_HEIGHT / 2, 'storm_bg').setAlpha(0.65);

        // Left panel — Trapped family on flooded rooftop
        this.add.rectangle(GAME_WIDTH / 4, GAME_HEIGHT / 2 + 50, GAME_WIDTH / 2 - 20, 200, 0x000000, 0.4).setStrokeStyle(2, 0xE74C3C);
        this.add.text(GAME_WIDTH / 4, 90, 'STRANDED RESIDENTS', { fontSize: '13px', fontFamily: "'Press Start 2P', monospace", color: '#E74C3C', fontStyle: 'bold' }).setOrigin(0.5);

        // Flooded roof base
        var roofBase = this.add.rectangle(GAME_WIDTH / 4, GAME_HEIGHT / 2 + 70, 120, 50, 0x8B4513, 0.7);
        // Distorted floodwater building surface reflection
        var roofReflect = this.add.rectangle(GAME_WIDTH / 4, GAME_HEIGHT / 2 + 105, 110, 15, 0x5DADE2, 0.22);
        this.tweens.add({ targets: roofReflect, scaleX: 1.15, alpha: 0.1, duration: 900, yoyo: true, repeat: -1 });

        // Flood water ripple around house
        var roofWater = this.add.rectangle(GAME_WIDTH / 4, GAME_HEIGHT / 2 + 95, 160, 25, 0x1A5276, 0.6);
        this.tweens.add({ targets: roofWater, x: roofWater.x + 6, duration: 1100, yoyo: true, repeat: -1, ease: 'Sine.easeInOut' });

        // Buoyant floating flood debris around rooftop (planks, barrels, tin sheets)
        var roofDebris = [
            { type: 'plank',  x: GAME_WIDTH / 4 - 60, y: GAME_HEIGHT / 2 + 96, w: 26, h: 6, color: 0x8B4513 },
            { type: 'barrel', x: GAME_WIDTH / 4 + 70, y: GAME_HEIGHT / 2 + 98, w: 14, h: 20, color: 0x2980B9 },
            { type: 'yero',   x: GAME_WIDTH / 4 - 85, y: GAME_HEIGHT / 2 + 94, w: 22, h: 10, key: 'yero' }
        ];
        roofDebris.forEach((deb, idx) => {
            var item = deb.key ? this.add.image(deb.x, deb.y, deb.key).setDisplaySize(deb.w, deb.h)
                               : this.add.rectangle(deb.x, deb.y, deb.w, deb.h, deb.color).setStrokeStyle(1, 0x1A5276);
            this.tweens.add({
                targets: item,
                y: item.y - 4,
                angle: { from: -6, to: 6 },
                duration: 1000 + idx * 250,
                yoyo: true,
                repeat: -1,
                ease: 'Sine.easeInOut'
            });
        });

        // Waterline foam edge caps along submerged roof base
        var roofFoam = this.add.image(GAME_WIDTH / 4, GAME_HEIGHT / 2 + 92, 'water_foam').setDisplaySize(130, 5).setAlpha(0.75);
        this.tweens.add({ targets: roofFoam, alpha: { from: 0.85, to: 0.4 }, duration: 850, yoyo: true, repeat: -1 });

        var e1 = this.add.image(GAME_WIDTH / 4 - 24, GAME_HEIGHT / 2 + 40, 'elderly').setDisplaySize(24, 36);
        var v1 = this.add.image(GAME_WIDTH / 4 + 14, GAME_HEIGHT / 2 + 40, 'villager').setDisplaySize(24, 36);
        var c1 = this.add.image(GAME_WIDTH / 4 - 6,  GAME_HEIGHT / 2 + 45, 'child').setDisplaySize(20, 30);
        var roofDog = this.addAspinDog(GAME_WIDTH / 4 + 36, GAME_HEIGHT / 2 + 48);
        [e1, v1, c1, roofDog].forEach((f, i) => this.tweens.add({ targets: f, y: f.y - 3, duration: 400, yoyo: true, repeat: -1, delay: i * 100 }));

        var sosMsg = this.add.image(GAME_WIDTH / 4, GAME_HEIGHT / 2 + 115, 'sos_msg').setDisplaySize(120, 32);
        this.tweens.add({ targets: sosMsg, alpha: { from: 1, to: 0.4 }, duration: 500, yoyo: true, repeat: -1 });

        // Right panel — DRRMC Emergency Operations Post
        this.add.rectangle(3 * GAME_WIDTH / 4, GAME_HEIGHT / 2 + 50, GAME_WIDTH / 2 - 20, 200, 0x000000, 0.4).setStrokeStyle(2, 0x2ECC71);
        this.add.text(3 * GAME_WIDTH / 4, 90, 'DRRMC RESCUE TEAM', { fontSize: '13px', fontFamily: "'Press Start 2P', monospace", color: '#2ECC71', fontStyle: 'bold' }).setOrigin(0.5);

        // DRRMC Operations Command Tent
        this.add.image(3 * GAME_WIDTH / 4, GAME_HEIGHT / 2 + 50, 'command_tent').setDisplaySize(96, 60);

        var r1 = this.add.image(3 * GAME_WIDTH / 4 - 45, GAME_HEIGHT / 2 + 65, 'responder').setDisplaySize(30, 45);
        var r2 = this.add.image(3 * GAME_WIDTH / 4 + 45, GAME_HEIGHT / 2 + 65, 'responder').setDisplaySize(30, 45);
        [r1, r2].forEach(r => this.add.image(r.x + 20, r.y - 18, 'phone').setDisplaySize(14, 24));

        // Glowing SOS Emergency Pulse over stranded family (Peer-to-peer LoRa SOS signal, no GPS)
        for (var b = 0; b < 3; b++) {
            var beaconRing = this.add.circle(GAME_WIDTH / 4, GAME_HEIGHT / 2 + 50, 18, 0xE74C3C, 0).setStrokeStyle(2, 0xE74C3C, 0.9);
            this.tweens.add({
                targets: beaconRing,
                scaleX: { from: 0.5, to: 2.8 },
                scaleY: { from: 0.5, to: 2.8 },
                alpha: { from: 0.9, to: 0 },
                duration: 1600,
                delay: b * 500,
                repeat: -1,
                ease: 'Quad.easeOut'
            });
        }
        var sosBadge = this.add.text(GAME_WIDTH / 4, GAME_HEIGHT / 2 + 15, 'SOS', {
            fontSize: '14px',
            fontFamily: "'Press Start 2P', monospace",
            color: '#FFFFFF',
            backgroundColor: '#E74C3C',
            padding: { x: 14, y: 7 },
            fontStyle: 'bold'
        }).setOrigin(0.5).setAlpha(0);
        this.tweens.add({ targets: sosBadge, alpha: 1, duration: 400, delay: 400 });

        // Signal animation between panels
        this.time.delayedCall(2200, () => {
            soundManager.playSignalBeep();
            for (var w = 0; w < 3; w++) {
                var wave = this.add.circle(GAME_WIDTH / 2, GAME_HEIGHT / 2 + 110, 10, 0x00FF88, 0).setStrokeStyle(2, 0x00FF88, 0.6);
                this.tweens.add({ targets: wave, scaleX: { from: 0.5, to: 3 }, scaleY: { from: 0.5, to: 3 }, alpha: { from: 0.6, to: 0 }, duration: 1500, delay: w * 400, repeat: -1, repeatDelay: 500 });
            }
            var packetGlow = this.add.circle(GAME_WIDTH / 2 - 80, GAME_HEIGHT / 2 + 110, 10, 0x00FF88, 0.3);
            var packet     = this.add.circle(GAME_WIDTH / 2 - 80, GAME_HEIGHT / 2 + 110,  5, 0x00FF88, 0.9);
            this.tweens.add({ targets: [packet, packetGlow], x: GAME_WIDTH / 2 + 80, duration: 1500, ease: 'Power2' });
            this.tweens.add({ targets: packetGlow, scaleX: { from: 1, to: 2 }, scaleY: { from: 1, to: 2 }, alpha: { from: 0.3, to: 0 }, duration: 750, yoyo: true, repeat: -1 });
        });

        // ============================================================
        // COMPLETE CITIZEN RESCUE SEQUENCE
        // ============================================================
        this.time.delayedCall(4200, () => {
            soundManager.playJeepneyHorn();

            if (!this.textures.exists('rescue_truck')) {
                var truckCanvas = this.textures.createCanvas('rescue_truck', 80, 36);
                var tCtx = truckCanvas.context;

                // Main heavy truck body (safety red with white stripe)
                tCtx.fillStyle = '#922B21'; tCtx.fillRect(0, 8, 80, 22);
                tCtx.fillStyle = '#C0392B'; tCtx.fillRect(1, 9, 78, 20);
                tCtx.fillStyle = '#E74C3C'; tCtx.fillRect(2, 9, 76, 5); // roof highlight
                tCtx.fillStyle = '#FFFFFF'; tCtx.fillRect(0, 18, 55, 3); // reflective side stripe

                // Elevated driver cab
                tCtx.fillStyle = '#78281F'; tCtx.fillRect(54, 2, 24, 11);
                tCtx.fillStyle = '#C0392B'; tCtx.fillRect(55, 3, 22, 10);

                // Windshield with diagonal glare gleam
                tCtx.fillStyle = '#2C3E50'; tCtx.fillRect(57, 4, 18, 8);
                tCtx.fillStyle = '#85C1E9'; tCtx.fillRect(58, 5, 16, 6);
                tCtx.fillStyle = '#EBF5FB';
                tCtx.beginPath(); tCtx.moveTo(60, 5); tCtx.lineTo(65, 5); tCtx.lineTo(61, 11); tCtx.closePath(); tCtx.fill();

                // Front chrome radiator grille slats & bumper
                tCtx.fillStyle = '#BDC3C7'; tCtx.fillRect(76, 14, 4, 14);
                tCtx.fillStyle = '#37474F';
                tCtx.fillRect(77, 16, 3, 2); tCtx.fillRect(77, 20, 3, 2); tCtx.fillRect(77, 24, 3, 2);
                tCtx.fillStyle = '#F1C40F'; tCtx.fillRect(75, 10, 5, 4); // headlights
                tCtx.fillStyle = '#FFFFFF'; tCtx.fillRect(77, 11, 2, 2);

                // Heavy knobby tires with steel wheel rims
                [18, 62].forEach(wx => {
                    tCtx.fillStyle = '#111827';
                    tCtx.beginPath(); tCtx.arc(wx, 30, 6.5, 0, Math.PI * 2); tCtx.fill();
                    tCtx.fillStyle = '#BDC3C7';
                    tCtx.beginPath(); tCtx.arc(wx, 30, 3.5, 0, Math.PI * 2); tCtx.fill();
                    tCtx.fillStyle = '#37474F';
                    tCtx.beginPath(); tCtx.arc(wx, 30, 1.5, 0, Math.PI * 2); tCtx.fill();
                });

                // Emergency vehicle text badge
                tCtx.fillStyle = '#FFFFFF'; tCtx.font = "bold 7px 'Share Tech Mono', monospace";
                tCtx.fillText('DRRMC', 14, 16);

                truckCanvas.refresh();
            }

            // Waiting DRRMC Rescue Truck on dry land
            var truck = this.add.image(GAME_WIDTH + 80, GAME_HEIGHT / 2 + 105, 'rescue_truck').setDisplaySize(80, 36);
            var redStrobe  = this.add.circle(truck.x + 20, truck.y - 18, 4, 0xFF0000, 0.95);
            var blueStrobe = this.add.circle(truck.x + 28, truck.y - 18, 4, 0x0088FF, 0.95);
            this.tweens.add({ targets: redStrobe, alpha: { from: 1, to: 0.1 }, duration: 120, yoyo: true, repeat: -1 });
            this.tweens.add({ targets: blueStrobe, alpha: { from: 0.1, to: 1 }, duration: 120, yoyo: true, repeat: -1 });

            // Truck suspension bounce while driving in
            this.tweens.add({
                targets: truck,
                y: { from: truck.y - 1.5, to: truck.y + 1.5 },
                duration: 150,
                yoyo: true,
                repeat: 12,
                ease: 'Sine.easeInOut'
            });

            // Truck pulls in smoothly from the right to meet the rescue boat
            this.tweens.add({
                targets: [truck, redStrobe, blueStrobe],
                x: '-=280',
                duration: 1800,
                ease: 'Cubic.easeOut'
            });

            // DRRMC Inflatable Rubber Rescue Boat arrives and docks alongside the flooded roof
            var rescueBoat  = this.add.image(-40, GAME_HEIGHT / 2 + 82, 'rescue_boat').setDisplaySize(76, 30);
            var boatWake    = this.add.image(-70, GAME_HEIGHT / 2 + 85, 'water_foam').setDisplaySize(32, 6);
            var searchlight = this.add.triangle(-20, GAME_HEIGHT / 2 + 75, 0, 0, 130, -35, 130, 35, 0xFFFF88, 0.22);

            // Volumetric searchlight sweeping cone scanning rooftops
            this.tweens.add({
                targets: searchlight,
                angle: { from: -14, to: 14 },
                alpha: { from: 0.18, to: 0.32 },
                duration: 600,
                yoyo: true,
                repeat: 3,
                ease: 'Sine.easeInOut'
            });
            
            var dockX = GAME_WIDTH / 4 + 48;
            this.tweens.add({ targets: rescueBoat,  x: dockX, duration: 1800, ease: 'Power2.easeOut' });
            this.tweens.add({ targets: boatWake,    x: dockX - 32, duration: 1800, ease: 'Power2.easeOut' });
            this.tweens.add({ targets: searchlight, x: dockX + 20, duration: 1800, ease: 'Power2.easeOut' });

            // Step 1: Citizens board the rescue boat with individual parabolic jump trajectories (t = 2.0s)
            this.time.delayedCall(2000, () => {
                // Child hops into front of boat with parabolic jump arc
                this.tweens.add({ targets: c1, x: dockX - 18, duration: 400, ease: 'Linear' });
                this.tweens.add({
                    targets: c1, y: GAME_HEIGHT / 2 + 22, duration: 180, ease: 'Quad.easeOut',
                    onComplete: () => { this.tweens.add({ targets: c1, y: GAME_HEIGHT / 2 + 76, duration: 220, ease: 'Quad.easeIn' }); }
                });

                // Lola is assisted into center of boat with parabolic arc
                this.time.delayedCall(300, () => {
                    this.tweens.add({ targets: e1, x: dockX - 2, duration: 450, ease: 'Linear' });
                    this.tweens.add({
                        targets: e1, y: GAME_HEIGHT / 2 + 24, duration: 200, ease: 'Quad.easeOut',
                        onComplete: () => { this.tweens.add({ targets: e1, y: GAME_HEIGHT / 2 + 74, duration: 250, ease: 'Quad.easeIn' }); }
                    });
                });

                // Villager steps across roof edge into rear of boat
                this.time.delayedCall(600, () => {
                    this.tweens.add({ targets: v1, x: dockX + 16, duration: 450, ease: 'Linear' });
                    this.tweens.add({
                        targets: v1, y: GAME_HEIGHT / 2 + 24, duration: 200, ease: 'Quad.easeOut',
                        onComplete: () => { this.tweens.add({ targets: v1, y: GAME_HEIGHT / 2 + 74, duration: 250, ease: 'Quad.easeIn' }); }
                    });
                });

                // Dog leaps joyfully in high arc into the boat
                this.time.delayedCall(850, () => {
                    this.tweens.add({ targets: roofDog, x: dockX + 28, duration: 380, ease: 'Linear' });
                    this.tweens.add({
                        targets: roofDog, y: GAME_HEIGHT / 2 + 26, duration: 170, ease: 'Quad.easeOut',
                        onComplete: () => { this.tweens.add({ targets: roofDog, y: GAME_HEIGHT / 2 + 80, duration: 210, ease: 'Quad.easeIn' }); }
                    });
                });

                // Step 2: Boat motors across the floodwater carrying the family to the rescue truck
                this.time.delayedCall(1600, () => {
                    soundManager.playJeepneyHorn();
                    var boatGroup = [rescueBoat, boatWake, searchlight, c1, e1, v1, roofDog];

                    // Trailing water foam wake particles behind rescue boat
                    var wakeTimer = this.time.addEvent({
                        delay: 130,
                        callback: () => {
                            var wakePuff = this.add.circle(rescueBoat.x - 36, GAME_HEIGHT / 2 + 86 + Phaser.Math.Between(-3, 3), Phaser.Math.Between(3, 6), 0xFFFFFF, 0.75);
                            this.tweens.add({
                                targets: wakePuff,
                                x: wakePuff.x - 24,
                                scaleX: 2.2, scaleY: 1.5,
                                alpha: 0,
                                duration: 480,
                                onComplete: () => wakePuff.destroy()
                            });
                        },
                        repeat: 16
                    });

                    this.tweens.add({
                        targets: boatGroup,
                        x: '+=380',
                        duration: 2200,
                        ease: 'Power2.easeInOut',
                        onComplete: () => {
                            // Step 3: Family transfers safely into the covered rescue truck
                            this.tweens.add({
                                targets: [c1, e1, v1, roofDog],
                                alpha: 0,
                                scaleX: 0.5,
                                scaleY: 0.5,
                                duration: 400
                            });

                            // "RESCUED & SAFE!" status celebration badge
                            var safeBadge = this.add.text(truck.x, truck.y - 45, '★ RESCUED & SAFE! ★', {
                                fontSize: '13px', fontFamily: 'Courier New', color: '#00FF88', fontStyle: 'bold',
                                backgroundColor: '#000000cc', padding: { x: 8, y: 4 }
                            }).setOrigin(0.5).setAlpha(0);
                            this.tweens.add({ targets: safeBadge, alpha: 1, scaleX: { from: 0.5, to: 1.1 }, scaleY: { from: 0.5, to: 1.1 }, duration: 400, ease: 'Back.easeOut' });

                            // Celebration fireworks burst
                            for (var s = 0; s < 18; s++) {
                                var angle = (s / 18) * Math.PI * 2;
                                var star  = this.add.circle(truck.x, truck.y - 30, 5, Math.random() > 0.5 ? 0xF1C40F : 0x00FF88, 0.95);
                                this.tweens.add({
                                    targets: star,
                                    x: star.x + Math.cos(angle) * 75,
                                    y: star.y + Math.sin(angle) * 75,
                                    alpha: 0, scaleX: 0, scaleY: 0,
                                    duration: 750, ease: 'Power2',
                                    onComplete: () => star.destroy()
                                });
                            }
                            soundManager.playSuccess();

                            // Step 4: Rescue Truck drives off to Evacuation Center with flashing sirens
                            this.time.delayedCall(1200, () => {
                                // Rescue truck exhaust smoke puffs from muffler
                                var exhaustTimer = this.time.addEvent({
                                    delay: 110,
                                    callback: () => {
                                        var puff = this.add.circle(truck.x - 38, truck.y + 12, Phaser.Math.Between(4, 8), 0xBDC3C7, 0.7);
                                        this.tweens.add({
                                            targets: puff,
                                            x: puff.x - Phaser.Math.Between(20, 45),
                                            y: puff.y - Phaser.Math.Between(4, 14),
                                            scaleX: 2.6, scaleY: 2.6,
                                            alpha: 0,
                                            duration: 650,
                                            ease: 'Cubic.easeOut',
                                            onComplete: () => puff.destroy()
                                        });
                                    },
                                    repeat: 14
                                });

                                this.tweens.add({
                                    targets: [truck, redStrobe, blueStrobe, safeBadge],
                                    x: GAME_WIDTH + 160,
                                    duration: 1800,
                                    ease: 'Power2.easeIn'
                                });
                            });
                        }
                    });
                });
            });
        });

        // Titles
        this.add.text(GAME_WIDTH / 2, 30, 'RESCUE COORDINATION', { fontSize: '20px', fontFamily: "'Press Start 2P', monospace", color: '#00FF88', fontStyle: 'bold' }).setOrigin(0.5);
        this.add.text(GAME_WIDTH / 2, 60, 'SOS Received → Citizens Rescued & Evacuated', { fontSize: '16px', fontFamily: "'Share Tech Mono', monospace", color: '#FFFFFF' }).setOrigin(0.5);

        // Narrator HUD panel for localized rescue dispatch explanation (sequenced before responder dialogue)
        this.time.delayedCall(500, () => {
            if (typeof showNarratorHUD === 'function') {
                showNarratorHUD(this, 'Rescue Operations', 'Localized P2P SOS signals guide DRRMC rescue boat and responders directly to stranded survivors.', 4800);
            }
        });

        this.villagers = {
            Family:    { x: GAME_WIDTH / 4,       y: 135 },
            family:    { x: GAME_WIDTH / 4,       y: 135 },
            Responder: { x: 3 * GAME_WIDTH / 4,   y: 135 },
            responder: { x: 3 * GAME_WIDTH / 4,   y: 135 }
        };
        // Dialogue sequence (Classic Paper White Comic: overhead above stranded roof & DRRMC responder post)
        playDialogue(this, 'scene7', speaker => (speaker === 'Family' || speaker === 'family')
            ? { x: GAME_WIDTH / 4, y: 195, charX: GAME_WIDTH / 4, charY: 280, width: 220 }
            : { x: 3 * GAME_WIDTH / 4, y: 205, charX: 3 * GAME_WIDTH / 4, charY: 300, width: 215 });

        this.transitionTo('Scene7_5TechnicalDiagram', 17000);
    }
}

// ============================================================
// SCENE 7.5: Technical Diagram
// ============================================================
class Scene7_5TechnicalDiagram extends SceneBase {
    constructor() { super('Scene7_5TechnicalDiagram'); }

    create() {
        updateProgressBar(8);
        this.cameras.main.fadeIn(600);
        if (soundManager.currentMusic !== 'hope') soundManager.crossfadeToMusic('hope');
        this.add.image(GAME_WIDTH / 2, GAME_HEIGHT / 2, 'storm_bg').setAlpha(0.92);

        // Procedural PCB motherboard copper bus trace lines
        var pcbGfx = this.add.graphics();
        pcbGfx.lineStyle(1.5, 0x00FF88, 0.22);
        for (var pcbX = 80; pcbX < GAME_WIDTH - 80; pcbX += 60) {
            pcbGfx.beginPath(); pcbGfx.moveTo(pcbX, 80); pcbGfx.lineTo(pcbX + 30, 110); pcbGfx.lineTo(pcbX + 30, GAME_HEIGHT - 70); pcbGfx.strokePath();
        }

        this.add.text(GAME_WIDTH / 2, 32, 'SYSTEM ARCHITECTURE', { fontSize: '20px', fontFamily: "'Press Start 2P', monospace", color: '#00FF88', fontStyle: 'bold' }).setOrigin(0.5);
        this.add.text(GAME_WIDTH / 2, 60, 'ESP32 Hardware Pipeline & Priority Arbitration Engine', { fontSize: '15px', fontFamily: "'Share Tech Mono', monospace", color: '#FFFFFF' }).setOrigin(0.5);

        // System Hardware Pipeline Boxes
        var boxes = [
            { x: 130, y: 140, label: 'Smartphone\n(Host USB-C)', color: 0x3498DB, w: 135, h: 56 },
            { x: 340, y: 140, label: 'ESP32 MCU\n(ResQPlug)',     color: 0x2ECC71, w: 135, h: 56 },
            { x: 550, y: 140, label: 'SX1276 LoRa\n(433MHz RF)',    color: 0xF39C12, w: 135, h: 56 },
            { x: 760, y: 140, label: 'Mesh Nodes\n(Relay Hops)',    color: 0xE74C3C, w: 135, h: 56 }
        ];

        boxes.forEach((box, i) => {
            var rect = this.add.rectangle(box.x, box.y, box.w, box.h, box.color, 0.82).setStrokeStyle(2, 0xFFFFFF).setAlpha(0);
            var text = this.add.text(box.x, box.y, box.label, {
                fontSize: '13px', fontFamily: "'Share Tech Mono', monospace", color: '#FFFFFF', fontStyle: 'bold', align: 'center'
            }).setOrigin(0.5).setAlpha(0);
            this.tweens.add({ targets: [rect, text], alpha: 1, duration: 400, delay: i * 450 });
            this.time.delayedCall(i * 450 + 200, () => soundManager.playSignalBeep());
        });

        // 5V USB-OTG Host Power Delivery Indicator (Phone -> ESP32)
        var otgTag = this.add.text(235, 100, '⚡ 5V OTG HOST POWER (BATTERY-FREE)', {
            fontSize: '12px', fontFamily: "'VT323', monospace", color: '#00FF88', backgroundColor: '#000000dd', padding: { x: 6, y: 2 }
        }).setOrigin(0.5).setAlpha(0);
        this.tweens.add({ targets: otgTag, alpha: 1, duration: 400, delay: 900 });

        // SPI Bus Connection Dataflow between ESP32 and SX1276
        var spiTag = this.add.text(445, 100, 'SPI BUS (MOSI / MISO / SCK)', {
            fontSize: '12px', fontFamily: "'VT323', monospace", color: '#F1C40F', backgroundColor: '#000000dd', padding: { x: 6, y: 2 }
        }).setOrigin(0.5).setAlpha(0);
        this.tweens.add({ targets: spiTag, alpha: 1, duration: 400, delay: 1400 });

        // Bus Connector Vectors with Data Energy Pulses
        var arrows = [
            { x1: 198, x2: 272, y: 140, color: 0x00FF88 },
            { x1: 408, x2: 482, y: 140, color: 0xF1C40F },
            { x1: 618, x2: 692, y: 140, color: 0xE74C3C }
        ];

        arrows.forEach((arrow, i) => {
            var gfx = this.add.graphics();
            gfx.lineStyle(2.5, arrow.color, 0.85);
            gfx.beginPath();
            gfx.moveTo(arrow.x1, arrow.y);
            gfx.lineTo(arrow.x2 - 4, arrow.y);
            gfx.strokePath();

            gfx.fillStyle(arrow.color, 0.95);
            gfx.beginPath();
            gfx.moveTo(arrow.x2, arrow.y);
            gfx.lineTo(arrow.x2 - 8, arrow.y - 5);
            gfx.lineTo(arrow.x2 - 8, arrow.y + 5);
            gfx.closePath();
            gfx.fill();

            // SPI / Data packet pulse
            var busPulse = this.add.circle(arrow.x1, arrow.y, 4, arrow.color, 0.95);
            this.tweens.add({
                targets: busPulse,
                x: arrow.x2 - 4,
                duration: 700,
                delay: i * 300,
                repeat: -1,
                repeatDelay: 400
            });
        });

        // Moving data packet along full hardware path
        var packetGlow = this.add.circle(130, 140, 12, 0x00FF88, 0.3).setAlpha(0);
        var packet     = this.add.circle(130, 140,  6, 0x00FF88, 0.9).setAlpha(0);
        this.tweens.add({ targets: [packet, packetGlow], alpha: 1, duration: 200, delay: 2400 });
        this.tweens.add({ targets: [packet, packetGlow], x: 760, duration: 2800, delay: 2600, ease: 'Linear' });
        this.tweens.add({ targets: packetGlow, scaleX: { from: 1, to: 1.8 }, scaleY: { from: 1, to: 1.8 }, alpha: { from: 0.3, to: 0 }, duration: 600, yoyo: true, repeat: -1, delay: 2600 });
        this.time.delayedCall(2600, () => soundManager.playMessageSent());

        // ============================================================
        // PRIORITY ALGORITHM BARS
        // ============================================================
        this.add.text(GAME_WIDTH / 2, 245, 'PRIORITY MESSAGE QUEUING ARBITRATION', {
            fontSize: '15px', fontFamily: "'Press Start 2P', monospace", color: '#F1C40F', fontStyle: 'bold'
        }).setOrigin(0.5);

        var priorities = [
            { label: 'HIGH: SOS / Emergency [Weight: 95]', color: '#E74C3C', y: 285, w: 320 },
            { label: 'MEDIUM: Evacuation Relief [Weight: 60]', color: '#F39C12', y: 320, w: 220 },
            { label: 'LOW: Status / Telemetry [Weight: 25]', color: '#2ECC71', y: 355, w: 140 }
        ];

        priorities.forEach((p, i) => {
            var bar = this.add.rectangle(GAME_WIDTH / 2 - 80, p.y, 0, 20, Phaser.Display.Color.HexStringToColor(p.color).color, 0.85).setStrokeStyle(1, 0xFFFFFF);
            this.tweens.add({ targets: bar, width: p.w, duration: 750, delay: 3200 + i * 250, ease: 'Power2' });
            this.add.text(GAME_WIDTH / 2 + 95, p.y, p.label, { fontSize: '13px', fontFamily: "'Share Tech Mono', monospace", color: p.color }).setOrigin(0, 0.5);
        });

        // ============================================================
        // TECHNICAL RF SPECIFICATIONS RETRO CARD
        // ============================================================
        var specCard = this.add.rectangle(GAME_WIDTH / 2, 425, 800, 44, 0x0A0F1D, 0.94).setStrokeStyle(1.8, 0x00FF88, 0.85);
        var specText = this.add.text(GAME_WIDTH / 2, 425, 'ESP32 MCU | SX1276 LoRa | 433MHz ISM Band | +20dBm PA | 115200 Baud | 5V OTG Power', {
            fontSize: '13px', fontFamily: "'Share Tech Mono', monospace", color: '#00FF88', fontStyle: 'bold'
        }).setOrigin(0.5);
        this.tweens.add({ targets: specCard, strokeAlpha: { from: 0.95, to: 0.35 }, duration: 900, yoyo: true, repeat: -1 });

        // Narrator HUD panel for system hardware architecture explanation
        this.time.delayedCall(500, () => {
            if (typeof showNarratorHUD === 'function') {
                showNarratorHUD(this, 'Hardware Architecture', 'Low-power ESP32 MCU paired with 433MHz LoRa transceiver powered directly via phone USB 5V OTG.', 8000);
            }
        });

        this.transitionTo('Scene8Resolution', 15000);
    }
}

// ============================================================
// SCENE 8: Resolution & Logo
// ============================================================
class Scene8Resolution extends SceneBase {
    constructor() { super('Scene8Resolution'); }

    create() {
        updateProgressBar(9);

        if (!this.textures.exists('sunrise_bg')) {
            var canvas = this.textures.createCanvas('sunrise_bg', GAME_WIDTH, GAME_HEIGHT);
            var ctx    = canvas.context;
            var grad   = ctx.createLinearGradient(0, 0, 0, GAME_HEIGHT);
            grad.addColorStop(0,   '#F39C12');
            grad.addColorStop(0.4, '#F1C40F');
            grad.addColorStop(1,   '#E67E22');
            ctx.fillStyle = grad; ctx.fillRect(0, 0, GAME_WIDTH, GAME_HEIGHT);
            canvas.refresh();
        }

        this.cameras.main.fadeIn(1200);
        soundManager.crossfadeToMusic('victory');
        this.add.image(GAME_WIDTH / 2, GAME_HEIGHT / 2, 'sunrise_bg');

        // Golden sunrise sunbeams (16-shaft golden radiance)
        var sunbeamGfx = this.add.graphics();
        sunbeamGfx.fillStyle(0xFFFFFF, 0.08);
        for (var b = 0; b < 16; b++) {
            var ang = (b / 16) * Math.PI * 2;
            sunbeamGfx.beginPath();
            sunbeamGfx.moveTo(GAME_WIDTH / 2, GAME_HEIGHT / 2 - 50);
            sunbeamGfx.lineTo(GAME_WIDTH / 2 + Math.cos(ang - 0.10) * 600, (GAME_HEIGHT / 2 - 50) + Math.sin(ang - 0.10) * 600);
            sunbeamGfx.lineTo(GAME_WIDTH / 2 + Math.cos(ang + 0.10) * 600, (GAME_HEIGHT / 2 - 50) + Math.sin(ang + 0.10) * 600);
            sunbeamGfx.closePath();
            sunbeamGfx.fill();
        }
        this.tweens.add({ targets: sunbeamGfx, angle: 360, duration: 40000, repeat: -1, ease: 'Linear' });

        // Mountain backdrop (golden morning haze)
        this.addMountainBackdrop(GAME_HEIGHT - 170, 0.45, 0xF39C12);

        // Restored buildings, Sari-Sari Store, Panaderia, Bahay Kubo, Tanod Outpost, Welcome Arch & Palm Trees
        this.addWelcomeArch(480, GAME_HEIGHT - 95);
        this.addTanodOutpost(80, GAME_HEIGHT - 65);
        this.addPalmTree(60,  GAME_HEIGHT - 65, 1.15);
        this.addPalmTree(910, GAME_HEIGHT - 65, 1.15);
        this.addCalamansiTree(360, GAME_HEIGHT - 60, 1.0);
        this.addCalamansiTree(780, GAME_HEIGHT - 60, 1.0);
        this.addSariSariStore(180, GAME_HEIGHT - 65);
        this.addPanaderia(680, GAME_HEIGHT - 65);
        this.addBahayKubo(860, GAME_HEIGHT - 60);

        // Drifting Bougainvillea flower petals (breeze across restored street)
        this.addDriftingPetals(24);

        // Community Relief Aid Distribution Table with relief cargo boxes & water jugs
        this.addReliefTable(490, GAME_HEIGHT - 48);
        var reliefBox1 = this.add.rectangle(476, GAME_HEIGHT - 54, 15, 12, 0xD4AC0D).setStrokeStyle(1, 0xB7950B);
        var reliefBox2 = this.add.rectangle(490, GAME_HEIGHT - 54, 15, 12, 0xD4AC0D).setStrokeStyle(1, 0xB7950B);
        var waterJug   = this.add.rectangle(508, GAME_HEIGHT - 54, 8, 14, 0x2980B9).setStrokeStyle(1, 0x1A5276);

        // Happy bouncing Aspin dog with tail wagging by relief table
        var happyDog = this.addAspinDog(435, GAME_HEIGHT - 32);
        this.tweens.add({ targets: happyDog, y: happyDog.y - 5, duration: 280, yoyo: true, repeat: -1, ease: 'Sine.easeInOut' });

        // Electric utility poles along restored street
        this.addElectricPoles([100, 480, 840], GAME_HEIGHT - 110);

        // Festive Philippine fiesta flags (banderitas with flutter)
        this.addBanderitas(90);

        // Paved road
        this.addRoadPavement(GAME_HEIGHT - 28);
        this.addGroundTiles('ground_tile', 0.5);

        // Animated celebratory jeepney driving past with horn
        this.addAnimatedJeepney(-100, GAME_WIDTH + 140, GAME_HEIGHT - 38, 8500, 500);

        // Happy villagers bouncing in celebration outside restored stores
        var positions = [150, 300, 570, 770];
        var types     = ['villager', 'vendor', 'child', 'responder'];
        positions.forEach((x, i) => {
            var v = this.add.image(x, GAME_HEIGHT - 68, types[i]).setDisplaySize(32, 48);
            this.tweens.add({ targets: v, y: v.y - 12, duration: 550, yoyo: true, repeat: -1, delay: i * 150, ease: 'Sine.easeInOut' });
            this.add.image(x + 20, GAME_HEIGHT - 86, 'resqplug').setDisplaySize(24, 12);
        });

        // Air-resistance drifting confetti celebration particles
        var confettiColors = [0xE74C3C, 0x2ECC71, 0xF1C40F, 0x3498DB, 0x9B59B6, 0xFF6B9D];
        for (var c = 0; c < 36; c++) {
            var conf = this.add.rectangle(
                Phaser.Math.Between(40, GAME_WIDTH - 40),
                Phaser.Math.Between(-50, 150),
                Phaser.Math.Between(4, 7),
                Phaser.Math.Between(6, 10),
                confettiColors[c % confettiColors.length]
            );
            this.tweens.add({
                targets: conf,
                y: GAME_HEIGHT + 20,
                x: conf.x + Phaser.Math.Between(-60, 60),
                angle: Phaser.Math.Between(180, 720),
                duration: Phaser.Math.Between(2500, 4500),
                repeat: -1,
                delay: Phaser.Math.Between(0, 3000)
            });
        }

        // Multi-stage fireworks cascade loop
        this.time.addEvent({
            delay: 550,
            callback: () => {
                var fx = Phaser.Math.Between(80, GAME_WIDTH - 80);
                var fy = Phaser.Math.Between(50, 190);
                var colors = [0xE74C3C, 0x2ECC71, 0xF1C40F, 0x3498DB, 0xFF6B9D, 0x00FF88];
                var color  = colors[Phaser.Math.Between(0, colors.length - 1)];
                for (var s = 0; s < 16; s++) {
                    var angle  = (s / 16) * Math.PI * 2;
                    var spark  = this.add.circle(fx, fy, 4, color, 0.95);
                    this.tweens.add({
                        targets: spark,
                        x: fx + Math.cos(angle) * Phaser.Math.Between(30, 80),
                        y: fy + Math.sin(angle) * Phaser.Math.Between(30, 80),
                        alpha: 0, scaleX: 0, scaleY: 0,
                        duration: Phaser.Math.Between(400, 750), ease: 'Power2'
                    });
                }
            },
            loop: true
        });

        // Logo container with 3D pop effect
        var logoContainer = this.add.container(GAME_WIDTH / 2, GAME_HEIGHT / 2 - 50);
        logoContainer.add(this.add.circle(0, 0, 82, 0x2ECC71, 0.92));
        logoContainer.add(this.add.circle(0, 0, 82).setStrokeStyle(3, 0x27AE60, 0.8));
        logoContainer.add(this.add.text(0, -12, 'ResQ', { fontSize: '36px', fontFamily: 'Courier New', color: '#FFFFFF', fontStyle: 'bold' }).setOrigin(0.5));
        logoContainer.add(this.add.text(0, 24,  'PLUG', { fontSize: '28px', fontFamily: 'Courier New', color: '#F1C40F', fontStyle: 'bold' }).setOrigin(0.5));
        this.tweens.add({ targets: logoContainer, scaleX: { from: 0, to: 1 }, scaleY: { from: 0, to: 1 }, duration: 1000, ease: 'Back.easeOut' });

        soundManager.playSuccess();

        var tagline = this.add.text(GAME_WIDTH / 2, GAME_HEIGHT / 2 + 60, 'Stay Connected When It Matters Most', {
            fontSize: '18px', fontFamily: 'Courier New', color: '#FFFFFF', fontStyle: 'bold'
        }).setOrigin(0.5).setAlpha(0);
        this.tweens.add({ targets: tagline, alpha: 1, duration: 800, delay: 1000 });

        ['Off-Grid Communication', 'USB-OTG LoRa Mesh', 'Priority Message Queuing', 'Low-Cost Emergency Solution'].forEach((feat, i) => {
            var txt = this.add.text(GAME_WIDTH / 2, GAME_HEIGHT / 2 + 95 + i * 26, feat, {
                fontSize: '14px', fontFamily: "'Share Tech Mono', monospace", color: '#F1C40F',
                backgroundColor: '#00000088', padding: { x: 10, y: 4 }
            }).setOrigin(0.5).setAlpha(0);
            this.tweens.add({ targets: txt, alpha: 1, duration: 500, delay: 1600 + i * 250 });
        });

        // Dialogue sequence (Classic Paper White Comic: celebratory festive bubble above sunrise crowd)
        playDialogue(this, 'scene8', () => ({ x: GAME_WIDTH / 2, y: 110, charX: GAME_WIDTH / 2, charY: 160, width: 240 }));

        this.transitionTo('Scene9Credits', 15500);
    }
}

// ============================================================
// SCENE 9: Credits
// ============================================================
class Scene9Credits extends SceneBase {
    constructor() { super('Scene9Credits'); }

    create() {
        updateProgressBar(10);
        this.cameras.main.fadeIn(1200);
        if (soundManager.currentMusic !== 'victory') soundManager.crossfadeToMusic('victory');

        this.add.rectangle(GAME_WIDTH / 2, GAME_HEIGHT / 2, GAME_WIDTH, GAME_HEIGHT, 0x1a1a2e);

        // Floating digital starfield / embers
        for (var st = 0; st < 35; st++) {
            var star = this.add.circle(
                Phaser.Math.Between(20, GAME_WIDTH - 20),
                Phaser.Math.Between(20, GAME_HEIGHT - 20),
                Phaser.Math.FloatBetween(1, 2.5),
                0x00FF88,
                Phaser.Math.FloatBetween(0.2, 0.7)
            );
            this.tweens.add({
                targets: star,
                y: star.y - Phaser.Math.Between(20, 60),
                alpha: { from: 0.7, to: 0.1 },
                duration: Phaser.Math.Between(3000, 6000),
                yoyo: true,
                repeat: -1,
                ease: 'Sine.easeInOut'
            });
        }

        // Title
        this.add.text(GAME_WIDTH / 2, 50,  'ResQPlug',                                  { fontSize: '32px', fontFamily: "'Press Start 2P', monospace", color: '#2ECC71', fontStyle: 'bold' }).setOrigin(0.5);
        this.add.text(GAME_WIDTH / 2, 90,  'A USB-OTG LoRa Mesh Communication Protocol', { fontSize: '13px', fontFamily: "'Share Tech Mono', monospace", color: '#FFFFFF' }).setOrigin(0.5);
        this.add.text(GAME_WIDTH / 2, 110, 'for Off-Grid Disaster Response',              { fontSize: '13px', fontFamily: "'Share Tech Mono', monospace", color: '#FFFFFF' }).setOrigin(0.5);

        this.add.rectangle(GAME_WIDTH / 2, 140, 420, 2, 0x2ECC71, 0.5);

        this.add.text(GAME_WIDTH / 2, 165, 'CAPSTONE PROJECT 2026 – 2027',  { fontSize: '14px', fontFamily: "'Press Start 2P', monospace", color: '#F1C40F', fontStyle: 'bold' }).setOrigin(0.5);
        this.add.text(GAME_WIDTH / 2, 190, 'University of Cebu Banilad',    { fontSize: '14px', fontFamily: "'Share Tech Mono', monospace", color: '#BDC3C7' }).setOrigin(0.5);
        this.add.text(GAME_WIDTH / 2, 210, 'College of Computer Studies',   { fontSize: '13px', fontFamily: "'Share Tech Mono', monospace", color: '#7F8C8D' }).setOrigin(0.5);

        this.add.text(GAME_WIDTH / 2, 245, 'DEVELOPED BY', { fontSize: '13px', fontFamily: "'Press Start 2P', monospace", color: '#7F8C8D', letterSpacing: 3 }).setOrigin(0.5);

        var teamMembers = [
            'KEIN IVAN BUANGJOG',
            'RHYZE OSORNO',
            'JASER VARGAS',
            'JAY TAGOTONGAN'
        ];
        teamMembers.forEach((member, i) => {
            var badgeBg = this.add.rectangle(GAME_WIDTH / 2, 270 + i * 26, 260, 20, 0x000000, 0.5)
                .setStrokeStyle(1, 0x2ECC71, 0.6)
                .setAlpha(0);
            var txt = this.add.text(GAME_WIDTH / 2, 270 + i * 26, member, {
                fontSize: '13px', fontFamily: "'Share Tech Mono', monospace", color: '#FFFFFF', fontStyle: 'bold'
            }).setOrigin(0.5).setAlpha(0);

            this.tweens.add({ targets: [badgeBg, txt], alpha: 1, duration: 500, delay: 800 + i * 250 });
            this.tweens.add({ targets: badgeBg, strokeAlpha: { from: 0.8, to: 0.3 }, duration: 900, yoyo: true, repeat: -1, delay: i * 250 });
        });

        this.add.text(GAME_WIDTH / 2, 400, 'Built with Phaser.js  |  LoRa Technology  |  ESP32', { fontSize: '13px', fontFamily: "'Share Tech Mono', monospace", color: '#7F8C8D' }).setOrigin(0.5);

        // Philippine flag accent bars
        [-40, 0, 40].forEach((offset, i) => {
            var colors = [0x0038A8, 0xCE1126, 0xFCD116];
            this.add.rectangle(GAME_WIDTH / 2 + offset * 1.5, 500, 70, 5, colors[i]);
        });

        soundManager.playUplifting();

        // Loop back to Scene 1 if Kiosk loop mode is active
        this.time.delayedCall(15000, () => {
            if (window.kioskLoop !== false) {
                this.cameras.main.fadeOut(2000);
                this.time.delayedCall(2000, () => this.scene.start('Scene1PeacefulMorning'));
            }
        });
    }
}

// ============================================================
// GAME CONFIG
// ============================================================
var config = {
    type: Phaser.AUTO,
    width: GAME_WIDTH,
    height: GAME_HEIGHT,
    parent: 'game-container',
    backgroundColor: '#1a1a2e',
    pixelArt: true,
    physics: {
        default: 'arcade',
        arcade: { gravity: { y: 0 }, debug: false }
    },
    scale: {
        mode: Phaser.Scale.FIT,
        autoCenter: Phaser.Scale.CENTER_BOTH
    },
    scene: [
        BootScene,
        Scene1PeacefulMorning,
        Scene2TyphoonApproaches,
        Scene3CommBlackout,
        Scene4ResQPlugIntro,
        Scene4_5BeforeAfter,
        Scene5MeshNetwork,
        Scene6PriorityMessaging,
        Scene7RescueCoord,
        Scene7_5TechnicalDiagram,
        Scene8Resolution,
        Scene9Credits
    ]
};

var game = null;

// ============================================================
// GAME BOOT — called from overlay button click
// ============================================================
function startGame() {
    try {
        game = new Phaser.Game(config);

        // ---- UI CONTROLS (attached after game created) ----
        window.kioskLoop = true;

        // Chapter selector dropdown
        var sceneSelect = document.getElementById('scene-select');
        if (sceneSelect) {
            sceneSelect.addEventListener('change', function () {
                var chosen = this.value;
                if (!chosen) return;
                soundManager.stopRain();
                soundManager.stopWind();
                soundManager.stopMusic();
                var active = game.scene.scenes.find(s => s.scene.isActive());
                if (active) {
                    active.cameras.main.fadeOut(300);
                    active.time.delayedCall(300, () => active.scene.start(chosen));
                } else {
                    game.scene.start(chosen);
                }
            });
        }

        // Mute toggle button
        var btnMute = document.getElementById('btn-mute');
        if (btnMute) {
            btnMute.addEventListener('click', function () {
                var isMuted = soundManager.toggleMute();
                btnMute.textContent = isMuted ? '🔇 Unmute' : '🔊 Mute';
            });
        }

        // Master Volume slider
        var volSlider = document.getElementById('vol-slider');
        if (volSlider) {
            volSlider.addEventListener('input', function () {
                soundManager.setMasterVolume(parseFloat(this.value));
                if (soundManager.isMuted) {
                    soundManager.unmute();
                    if (btnMute) btnMute.textContent = '🔊 Mute';
                }
            });
        }

        // Presentation Fullscreen toggle
        function toggleFullscreen() {
            if (!document.fullscreenElement) {
                var container = document.getElementById('game-container') || document.documentElement;
                if (container.requestFullscreen) {
                    container.requestFullscreen();
                } else if (container.webkitRequestFullscreen) {
                    container.webkitRequestFullscreen();
                }
            } else {
                if (document.exitFullscreen) {
                    document.exitFullscreen();
                }
            }
        }

        var btnFullscreen = document.getElementById('btn-fullscreen');
        if (btnFullscreen) {
            btnFullscreen.addEventListener('click', toggleFullscreen);
        }

        // Kiosk auto-replay loop toggle
        var btnLoop = document.getElementById('btn-loop');
        if (btnLoop) {
            btnLoop.addEventListener('click', function () {
                window.kioskLoop = !window.kioskLoop;
                btnLoop.textContent = window.kioskLoop ? '🔁 Loop: ON' : '🔁 Loop: OFF';
            });
        }

        document.getElementById('btn-replay').addEventListener('click', function () {
            soundManager.stopRain();
            soundManager.stopWind();
            soundManager.stopMusic();
            game.scene.stop();
            game.scene.start('BootScene');
        });

        var isPaused = false;
        document.getElementById('btn-pause').addEventListener('click', function () {
            isPaused = !isPaused;
            game.scene.scenes.forEach(function (scene) {
                if (scene.scene.isActive()) {
                    isPaused ? scene.scene.pause() : scene.scene.resume();
                }
            });
            document.getElementById('btn-pause').textContent = isPaused ? '▶ Resume' : '⏸ Pause';
        });

        document.getElementById('btn-next').addEventListener('click', function () {
            soundManager.stopRain();
            soundManager.stopWind();
            var active = game.scene.scenes.find(s => s.scene.isActive());
            if (!active) return;
            var idx = SCENE_ORDER.indexOf(active.scene.key);
            if (idx >= 0 && idx < SCENE_ORDER.length - 1) {
                active.cameras.main.fadeOut(400);
                active.time.delayedCall(400, () => active.scene.start(SCENE_ORDER[idx + 1]));
            }
        });

        document.getElementById('btn-prev').addEventListener('click', function () {
            soundManager.stopRain();
            soundManager.stopWind();
            var active = game.scene.scenes.find(s => s.scene.isActive());
            if (!active) return;
            var idx = SCENE_ORDER.indexOf(active.scene.key);
            if (idx > 0) {
                active.cameras.main.fadeOut(400);
                active.time.delayedCall(400, () => active.scene.start(SCENE_ORDER[idx - 1]));
            }
        });

        // Global presentation keyboard shortcuts
        window.addEventListener('keydown', function (e) {
            if (!gameStarted) return;
            if (e.target && (e.target.tagName === 'INPUT' || e.target.tagName === 'SELECT')) return;

            if (e.code === 'Space') {
                e.preventDefault();
                var pBtn = document.getElementById('btn-pause');
                if (pBtn) pBtn.click();
            } else if (e.code === 'ArrowRight') {
                e.preventDefault();
                var nBtn = document.getElementById('btn-next');
                if (nBtn) nBtn.click();
            } else if (e.code === 'ArrowLeft') {
                e.preventDefault();
                var prvBtn = document.getElementById('btn-prev');
                if (prvBtn) prvBtn.click();
            } else if (e.code === 'KeyM') {
                e.preventDefault();
                if (btnMute) btnMute.click();
            } else if (e.code === 'KeyF') {
                e.preventDefault();
                toggleFullscreen();
            }
        });
    } catch (error) {
        var log = document.getElementById('debug-log');
        if (log) {
            log.innerHTML += "<br><b>GAME BOOT ERROR:</b> " + error.message;
        }
        console.error("GAME BOOT ERROR:", error);
    }
}

// ============================================================
// START OVERLAY — user gesture unlocks Web Audio API
// ============================================================
var gameStarted = false;
function initAndStart() {
    if (gameStarted) return;
    gameStarted = true;

    // AudioContext must be created/resumed INSIDE a user gesture.
    soundManager.init();

    // Hide overlay with smooth fade
    var overlay = document.getElementById('start-overlay');
    if (overlay) {
        overlay.style.transition = 'opacity 0.4s ease';
        overlay.style.opacity    = '0';
        overlay.style.pointerEvents = 'none';
        setTimeout(function () { overlay.style.display = 'none'; }, 400);
    }

    // Boot Phaser after fade
    setTimeout(startGame, 150);
}

var btnStart = document.getElementById('btn-start');
if (btnStart) {
    btnStart.addEventListener('click', function (e) {
        e.stopPropagation();
        initAndStart();
    });
}

var startOverlay = document.getElementById('start-overlay');
if (startOverlay) {
    startOverlay.addEventListener('click', initAndStart);
}

window.addEventListener('keydown', function (e) {
    if (!gameStarted && (e.code === 'Space' || e.code === 'Enter')) {
        initAndStart();
    }
});

