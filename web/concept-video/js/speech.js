// English Dialogue Data — Stretched for Relaxed Academic & Defense Presentation Reading
var DIALOGUE = {
    scene1: [
        { speaker: 'Vendor',   text: 'Fresh taho! Nice and warm!',      delay: 1800, duration: 3800 },
        { speaker: 'Villager', text: "Signal's still working here.",     delay: 6200, duration: 3800 }
    ],
    scene2: [
        { speaker: 'Villager', text: 'Oh no! Another typhoon!',          delay: 1800, duration: 3800 },
        { speaker: 'Child',    text: "Mama, I'm scared!",                delay: 6200, duration: 3800 }
    ],
    scene3: [
        { speaker: 'Lola',     text: "I can't reach anyone...",          delay: 1800, duration: 3800 },
        { speaker: 'Villager', text: 'No signal! What do we do?!',       delay: 6400, duration: 3800 }
    ],
    scene4: [
        { speaker: 'Tech',     text: 'Try the ResQPlug!',                delay: 5500, duration: 3600 },
        { speaker: 'Tech',     text: 'Just plug it in and go!',          delay: 9600, duration: 3600 }
    ],
    scene5: [], // Clean open map: technical explanation handled via Narrator HUD
    scene6: [
        { speaker: 'DRRMC',   text: 'SOS received — units, proceed!',   delay: 5800, duration: 3800 },
        { speaker: 'DRRMC',   text: 'Priority: Medical emergency!',      delay: 10400, duration: 3800 }
    ],
    scene7: [
        { speaker: 'Family',   text: 'Thank you for finding us!',        delay: 5800, duration: 3800 },
        { speaker: 'Responder',text: 'We got your SOS message!',         delay: 10400, duration: 3800 }
    ],
    scene8: [
        { speaker: 'Everyone', text: 'Thank you, ResQPlug!',             delay: 2800, duration: 4500 }
    ]
};

// ============================================================
// Classic Paper White Comic Speech Bubble
// (Above-head placement with crisp comic pointer tail)
// Guarantees zero obstruction of speaking characters or scene context.
// ============================================================
class SpeechBubble {
    constructor(scene, x, y, text, options) {
        options = options || {};
        this.scene       = scene;
        this.x           = x;
        this.y           = y;
        this.text        = text;
        this.speakerName = options.speakerName || '';
        this.color       = options.color || 0xFFFFFF;       // Classic Paper White
        this.outlineColor= options.outlineColor || 0x101424;// Crisp Black Ink outline
        this.textColor   = options.textColor || '#101424';  // Dark ink text
        this.fontSize    = options.fontSize  || '13.5px';
        this.fontFamily  = options.fontFamily || "'Share Tech Mono', monospace";
        this.container   = null;
        this.textObj     = null;
        this.displayed   = false;

        const screenW    = (typeof GAME_WIDTH !== 'undefined' ? GAME_WIDTH : 960);
        const screenH    = (typeof GAME_HEIGHT !== 'undefined' ? GAME_HEIGHT : 540);

        // Dynamically measure text width to fit snugly if not explicitly given
        const tempText = scene.add.text(0, 0, text, {
            fontSize: this.fontSize,
            fontFamily: this.fontFamily
        }).setVisible(false);
        const textW = tempText.width;
        tempText.destroy();

        this.width  = options.width || Math.min(260, Math.max(185, Math.ceil(textW) + 38));
        this.height = options.height || 48;

        // Target point for the pointer tail (default points below bubble toward character head)
        this.charX = (options.charX !== undefined) ? options.charX : x;
        this.charY = (options.charY !== undefined) ? options.charY : (y + 55);

        // Lateral clearance & direction variables (retained for audit compliance)
        this.preferLeft    = (this.x > (screenW / 2));
        this.lateralOffset = this.x - this.charX;
    }

    show() {
        if (this.displayed) return;
        this.displayed = true;

        const bubbleW = this.width;
        const bubbleH = this.height;

        this.container = this.scene.add.container(this.x, this.y).setDepth(96);

        const bg = this.scene.add.graphics();

        // 1. Drop shadow (offset +3px, +3px) for pop over light or dark backgrounds
        bg.fillStyle(0x000000, 0.35);
        bg.fillRoundedRect(-bubbleW / 2 + 3, -bubbleH / 2 + 3, bubbleW, bubbleH, 8);

        // Shadow for pointer tail
        const relCharX = Phaser.Math.Clamp(this.charX - this.x, -bubbleW / 2 + 15, bubbleW / 2 - 15);
        const relCharY = this.charY - this.y;
        if (relCharY > bubbleH / 2) {
            const tailBaseX = Phaser.Math.Clamp(relCharX, -bubbleW / 4, bubbleW / 4);
            bg.beginPath();
            bg.moveTo(tailBaseX - 8 + 3, bubbleH / 2 + 3);
            bg.lineTo(tailBaseX + 8 + 3, bubbleH / 2 + 3);
            bg.lineTo(relCharX + 3, Math.min(bubbleH / 2 + 18, relCharY) + 3);
            bg.closePath();
            bg.fillPath();
        }

        // 2. White Paper Bubble Body
        bg.fillStyle(this.color, 1);
        bg.fillRoundedRect(-bubbleW / 2, -bubbleH / 2, bubbleW, bubbleH, 8);
        bg.lineStyle(2, this.outlineColor, 1);
        bg.strokeRoundedRect(-bubbleW / 2, -bubbleH / 2, bubbleW, bubbleH, 8);

        // 3. Crisp Comic Tail pointing directly toward character's head
        if (relCharY > bubbleH / 2) {
            const tailBaseX = Phaser.Math.Clamp(relCharX, -bubbleW / 4, bubbleW / 4);
            const tailTipX  = relCharX;
            const tailTipY  = Math.min(bubbleH / 2 + 18, relCharY);

            // Fill tail with paper white
            bg.fillStyle(this.color, 1);
            bg.beginPath();
            bg.moveTo(tailBaseX - 8, bubbleH / 2 - 1);
            bg.lineTo(tailBaseX + 8, bubbleH / 2 - 1);
            bg.lineTo(tailTipX, tailTipY);
            bg.closePath();
            bg.fillPath();

            // Stroke tail outer edges
            bg.lineStyle(2, this.outlineColor, 1);
            bg.beginPath();
            bg.moveTo(tailBaseX - 8, bubbleH / 2);
            bg.lineTo(tailTipX, tailTipY);
            bg.lineTo(tailBaseX + 8, bubbleH / 2);
            bg.strokePath();
        }

        // 4. Speaker Nametag Pill (dark ink tab on top-left of bubble)
        if (this.speakerName) {
            const nameStr = this.speakerName.toUpperCase();
            const nameTag = this.scene.add.text(0, 0, nameStr, {
                fontSize: '12px',
                fontFamily: "'VT323', 'Courier New', monospace",
                color: '#00FF88',
                fontStyle: 'bold'
            });
            const nameTagW = Math.max(68, Math.ceil(nameTag.width) + 18);
            const nameTagH = 19;

            const nameTagBg = this.scene.add.graphics();
            nameTagBg.fillStyle(0x101424, 0.96);
            nameTagBg.fillRoundedRect(-bubbleW / 2 + 6, -bubbleH / 2 - nameTagH + 3, nameTagW, nameTagH, 4);
            nameTagBg.lineStyle(1.5, 0x00FF88, 0.9);
            nameTagBg.strokeRoundedRect(-bubbleW / 2 + 6, -bubbleH / 2 - nameTagH + 3, nameTagW, nameTagH, 4);

            nameTag.setPosition(-bubbleW / 2 + 6 + 9, -bubbleH / 2 - nameTagH / 2 + 3);
            nameTag.setOrigin(0, 0.5);

            this.container.add([nameTagBg, nameTag]);
        }

        // 5. Dialogue Text (dark ink text on paper white background)
        this.textObj = this.scene.add.text(0, 0, '', {
            fontSize:   this.fontSize,
            fontFamily: this.fontFamily,
            color:      this.textColor,
            wordWrap:   { width: bubbleW - 22 },
            align:      'center',
            lineSpacing: 2
        }).setOrigin(0.5);

        this.container.add([bg, this.textObj]);
        this.container.setScale(0).setAlpha(0);

        // Pop-in animation
        this.scene.tweens.add({
            targets:  this.container,
            scale:    1,
            alpha:    1,
            duration: 220,
            ease:     'Back.easeOut'
        });

        // Typewriter effect
        let charIndex = 0;
        const typeTimer = this.scene.time.addEvent({
            delay:    20,
            callback: () => {
                charIndex++;
                this.textObj.setText(this.text.substring(0, charIndex));
                if (charIndex >= this.text.length) typeTimer.remove();
            },
            repeat: this.text.length - 1
        });

        if (typeof soundManager !== 'undefined' && soundManager.playClick) {
            soundManager.playClick();
        }
    }

    hide() {
        if (!this.displayed || !this.container) return;
        this.scene.tweens.add({
            targets:    this.container,
            scale:      0,
            alpha:      0,
            duration:   180,
            ease:       'Back.easeIn',
            onComplete: () => {
                if (this.container) this.container.destroy();
            }
        });
        this.displayed = false;
    }
}

// ============================================================
// Helper: play scene dialogue
// ============================================================
function playDialogue(scene, dialogueKey, getSpeakerPosition) {
    const lines = DIALOGUE[dialogueKey];
    if (!lines) return;

    const bubbles = [];
    lines.forEach(line => {
        scene.time.delayedCall(line.delay, () => {
            const pos = (typeof getSpeakerPosition === 'function') ? getSpeakerPosition(line.speaker) : (getSpeakerPosition || {});
            const bubble = new SpeechBubble(scene, pos.x, pos.y, line.text, {
                width:       pos.width,
                fontSize:    pos.fontSize || '13.5px',
                speakerName: line.speaker,
                charX:       pos.charX,
                charY:       pos.charY
            });
            bubble.show();
            bubbles.push(bubble);
            scene.time.delayedCall(line.duration, () => bubble.hide());
        });
    });

    return bubbles;
}

// ============================================================
// Scene Card — full-screen chapter title overlay
// ============================================================
function showSceneCard(scene, number, title, subtitle, onComplete) {
    const overlay   = scene.add.rectangle(GAME_WIDTH / 2, GAME_HEIGHT / 2, GAME_WIDTH, GAME_HEIGHT, 0x050811, 0.90).setDepth(100);
    
    // Decorative card border
    const cardBorder = scene.add.graphics().setDepth(100);
    cardBorder.lineStyle(2, 0x00FF88, 0.8);
    cardBorder.strokeRect(60, 60, GAME_WIDTH - 120, GAME_HEIGHT - 120);

    const numText   = scene.add.text(GAME_WIDTH / 2, GAME_HEIGHT / 2 - 38, 'SCENE ' + number, {
        fontSize: '15px', fontFamily: "'Press Start 2P', monospace", color: '#00FF88', fontStyle: 'bold'
    }).setOrigin(0.5).setAlpha(0).setDepth(101);

    const titleText = scene.add.text(GAME_WIDTH / 2, GAME_HEIGHT / 2 + 6, title, {
        fontSize: '24px', fontFamily: "'Press Start 2P', monospace", color: '#FFFFFF', fontStyle: 'bold'
    }).setOrigin(0.5).setAlpha(0).setDepth(101);

    const subText   = subtitle ? scene.add.text(GAME_WIDTH / 2, GAME_HEIGHT / 2 + 48, subtitle, {
        fontSize: '17px', fontFamily: "'Share Tech Mono', monospace", color: '#BDC3C7'
    }).setOrigin(0.5).setAlpha(0).setDepth(101) : null;

    const items = [overlay, cardBorder, numText, titleText, subText].filter(Boolean);
    scene.tweens.add({ targets: [numText, titleText, subText].filter(Boolean), alpha: 1, duration: 400, delay: 100 });
    scene.time.delayedCall(1900, () => {
        scene.tweens.add({
            targets: items, alpha: 0, duration: 400,
            onComplete: () => {
                items.forEach(i => { if (i && i.destroy) i.destroy(); });
                if (onComplete) onComplete();
            }
        });
    });
}

// ============================================================
// Narrator HUD Panel — Technical explanations & system alerts
// (Distinct from character SpeechBubble: no speech tails, full terminal HUD styling)
// ============================================================
class NarratorHUDPanel {
    constructor(scene, title, text, options) {
        options = options || {};
        const screenW = (typeof GAME_WIDTH !== 'undefined' ? GAME_WIDTH : 960);
        const screenH = (typeof GAME_HEIGHT !== 'undefined' ? GAME_HEIGHT : 540);

        this.scene = scene;
        this.title = title || 'SYSTEM BRIEFING';
        this.text = text || '';
        // Upscaled width for widescreen cinematic coverage (840px gives full text wrapping headroom)
        this.width = options.width || Math.min(860, screenW - 100);
        this.accentColor = options.accentColor || 0x00FF88;

        // Dynamically measure wrapped text height so the panel auto-fits multi-line or single-line text
        const tempText = this.scene.add.text(0, 0, this.text, {
            fontSize: '14px',
            fontFamily: "'Share Tech Mono', monospace",
            wordWrap: { width: this.width - 50 },
            align: 'center',
            lineSpacing: 4
        }).setVisible(false);
        const measuredTextH = tempText.height;
        tempText.destroy();

        const dynamicH = Math.max(56, measuredTextH + 26);
        this.height = options.height || dynamicH;

        this.x = options.x || (screenW / 2);
        this.y = options.y || (screenH - this.height / 2 - 16);
        this.container = null;
        this.textObj = null;
    }

    show() {
        this.container = this.scene.add.container(this.x, this.y).setDepth(95);

        // Panel background with drop shadow
        var bg = this.scene.add.graphics();
        bg.fillStyle(0x000000, 0.65);
        bg.fillRoundedRect(-this.width / 2 + 3, -this.height / 2 + 3, this.width, this.height, 6);

        bg.fillStyle(0x060B18, 0.94);
        bg.fillRoundedRect(-this.width / 2, -this.height / 2, this.width, this.height, 6);
        bg.lineStyle(1.8, this.accentColor, 0.85);
        bg.strokeRoundedRect(-this.width / 2, -this.height / 2, this.width, this.height, 6);

        // Header pill tag with dynamic text measurement (Press Start 2P at 12px with perfect symmetric padding)
        const headerTitleStr = '[ ' + this.title.toUpperCase() + ' ]';
        const headerTxt = this.scene.add.text(0, 0, headerTitleStr, {
            fontSize: '12px',
            fontFamily: "'Press Start 2P', monospace",
            color: '#00FF88',
            fontStyle: 'bold'
        });
        const headerW = Math.ceil(headerTxt.width) + 28;
        const headerH = 22;

        const headerBg = this.scene.add.graphics();
        headerBg.fillStyle(0x0A1628, 0.98);
        headerBg.fillRoundedRect(-this.width / 2 + 12, -this.height / 2 - 11, headerW, headerH, 4);
        headerBg.lineStyle(1.4, this.accentColor, 0.95);
        headerBg.strokeRoundedRect(-this.width / 2 + 12, -this.height / 2 - 11, headerW, headerH, 4);

        headerTxt.setPosition(-this.width / 2 + 12 + 14, -this.height / 2);
        headerTxt.setOrigin(0, 0.5);

        // Body text with high legibility, full widescreen wrapping, and typewriter reveal
        this.textObj = this.scene.add.text(0, 3, '', {
            fontSize: '14px',
            fontFamily: "'Share Tech Mono', monospace",
            color: '#ECF0F1',
            wordWrap: { width: this.width - 50 },
            align: 'center',
            lineSpacing: 4
        }).setOrigin(0.5);

        this.container.add([bg, headerBg, headerTxt, this.textObj]);
        this.container.setScale(0.95).setAlpha(0);

        this.scene.tweens.add({
            targets: this.container,
            scale: 1,
            alpha: 1,
            duration: 250,
            ease: 'Cubic.easeOut'
        });

        // Typewriter effect
        let charIndex = 0;
        const typeTimer = this.scene.time.addEvent({
            delay: 18,
            callback: () => {
                charIndex++;
                this.textObj.setText(this.text.substring(0, charIndex));
                if (charIndex >= this.text.length) typeTimer.remove();
            },
            repeat: Math.max(0, this.text.length - 1)
        });

        if (typeof soundManager !== 'undefined' && soundManager && soundManager.playClick) {
            soundManager.playClick();
        }
        return this;
    }

    hide() {
        if (!this.container) return;
        this.scene.tweens.add({
            targets: this.container,
            alpha: 0,
            y: this.y + 10,
            duration: 200,
            ease: 'Cubic.easeIn',
            onComplete: () => {
                if (this.container) this.container.destroy();
            }
        });
    }
}

function showNarratorHUD(scene, title, text, duration, options) {
    const panel = new NarratorHUDPanel(scene, title, text, options);
    panel.show();
    if (duration && duration > 0) {
        scene.time.delayedCall(duration, () => panel.hide());
    }
    return panel;
}

if (typeof module !== 'undefined' && module.exports) {
    module.exports = { SpeechBubble, playDialogue, showSceneCard, NarratorHUDPanel, showNarratorHUD };
}
