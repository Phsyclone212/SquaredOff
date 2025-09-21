package com.example;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

/**
 * Simple Swing game: squares spawn when button pressed; circles spawn randomly and fight squares.
 * Implements HP, damage, upgrades, XP, money, levels and stage changes.
 */
public class GameApp {
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            GameFrame frame = new GameFrame();
            frame.setVisible(true);
        });
    }
}

class GameFrame extends JFrame {
    GamePanel panel;

    GameFrame() {
        setTitle("SquaredOff");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(800, 600);
        setLocationRelativeTo(null);

        // status labels above buttons (aligned to buttons)
        JLabel statusPurchasedLabel = new JLabel("Purchased: 0 (Cost: $1.00)"); // above spawn
        JLabel statusStrengthLabel = new JLabel("Strength: 1"); // above dmg upgrade
        JLabel statusHPLabel = new JLabel("HP: 10"); // above hp upgrade

        // stage stats (left) and money (right)
        JLabel stageStatsLabel = new JLabel("Stage: 1");
        JLabel moneyLabel = new JLabel("$25.00");
        moneyLabel.setFont(moneyLabel.getFont().deriveFont(16f));

        panel = new GamePanel(statusStrengthLabel, statusHPLabel, statusPurchasedLabel, stageStatsLabel, moneyLabel);
        setLayout(new BorderLayout());
        add(panel, BorderLayout.CENTER);

        JPanel bottom = new JPanel(new BorderLayout());

    // Center: labels above their buttons, then the buttons
        JPanel centerStack = new JPanel(new BorderLayout());
            JPanel labelsRow = new JPanel(new FlowLayout(FlowLayout.CENTER, 24, 2));
        // order: spawn, dmg, hp to match buttons order
    labelsRow.add(statusPurchasedLabel);
    labelsRow.add(statusStrengthLabel);
    labelsRow.add(statusHPLabel);
    // new speed label added later

    JPanel buttonsRow = new JPanel();
    JButton spawnBtn = new JButton("Spawn Square");
    JButton dmgUpgrade = new JButton("Upgrade Damage ($5)");
    JButton hpUpgrade = new JButton("Upgrade HP ($5)");
    JButton speedUpgrade = new JButton("Upgrade Speed ($5)");
        buttonsRow.add(spawnBtn);
        buttonsRow.add(dmgUpgrade);
        buttonsRow.add(hpUpgrade);
    buttonsRow.add(speedUpgrade);

    centerStack.add(labelsRow, BorderLayout.NORTH);
    centerStack.add(buttonsRow, BorderLayout.SOUTH);

        // place money label closer to the buttons
        moneyLabel.setForeground(Color.GREEN.darker());
        moneyLabel.setFont(moneyLabel.getFont().deriveFont(18f));
        JPanel moneyPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 24, 2));
        moneyPanel.add(moneyLabel);
        centerStack.add(moneyPanel, BorderLayout.EAST);

            bottom.add(centerStack, BorderLayout.CENTER);
            bottom.add(stageStatsLabel, BorderLayout.WEST);
        add(bottom, BorderLayout.SOUTH);

    spawnBtn.addActionListener(e -> panel.spawnSquareAtCenter());
    dmgUpgrade.addActionListener(e -> panel.upgradeDamage());
    hpUpgrade.addActionListener(e -> panel.upgradeHP());
    speedUpgrade.addActionListener(e -> panel.upgradeSpeed());

    // let panel control button states; provide references
    panel.setButtons(spawnBtn, dmgUpgrade, hpUpgrade, speedUpgrade);

        // Repaint on resize
        addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                panel.onResize();
            }
        });
    }
}

class GamePanel extends JPanel implements ActionListener {
    final List<Entity> squares = new ArrayList<>();
    final List<Entity> circles = new ArrayList<>();
    final Random rand = new Random();

    // status labels (provided by GameFrame)
    private JLabel statusStrengthLabel;
    private JLabel statusHPLabel;
    private JLabel statusPurchasedLabel;
    private JLabel stageStatsLabel;
    private JLabel moneyLabel;

    int score = 0;
    int stage = 1;
    double money = 0;
    int level = 1;
    int xp = 0;
    int xpToLevel = 10;

    int squareDamage = 1; // damage per hit
    int squareMaxHP = 10; // base hp
    int squareSize = 30; // base size
    int squareBorder = 1; // border thickness for squares
    double borderGrowthRate = 0.25; // slower border growth per HP upgrade
    int speedLevel = 1;
    int squareBaseSize = 20; // initial smaller squares

    // dynamic upgrade costs
    double dmgUpgradeCost = 5.0;
    double hpUpgradeCost = 5.0;
    double speedUpgradeCost = 5.0;
    final double upgradeScale = 1.15; // multiply cost per purchase

    int circleMaxHP = 10;
    Color circleColor = Color.RED;
    int spawnIntervalMillis = 2000; // initial slower spawn (ms)
    Timer spawnTimer;
    final List<PowerUp> powerUps = new ArrayList<>();
    Timer powerupTimer;
    boolean squaresImmune = false;
    Timer immuneTimer;

    final double baseSpawnCost = 1.0; // base cost per spawn
    double spawnCost = baseSpawnCost;
    int squaresPurchased = 0;

    Color bgColor = Color.DARK_GRAY;

    Timer timer;
    int tick = 0;
    int circlesDefeated = 0;
    int defeatsToAdvance = 10; // initial threshold

    GamePanel() {
        // start with $25
        money = 25;

        setBackground(bgColor);
        timer = new Timer(40, this); // ~25 FPS
        timer.start();

        // adjustable circle spawn timer (start slower)
        spawnTimer = new Timer(spawnIntervalMillis, e -> spawnCircleRandom());
        spawnTimer.start();

        // power-up spawn (random intervals)
        scheduleNextPowerup();

        // mouse click to collect power-ups
        addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                handleMouseClick(e.getX(), e.getY());
            }
        });
    }

    // New constructor used when GameFrame provides status labels
    GamePanel(JLabel strengthLabel, JLabel hpLabel, JLabel purchasedLabel) {
        this();
        this.statusStrengthLabel = strengthLabel;
        this.statusHPLabel = hpLabel;
        this.statusPurchasedLabel = purchasedLabel;
        updateStatusLabels();
    }

    // New constructor overload accepting stage & money labels
    GamePanel(JLabel strengthLabel, JLabel hpLabel, JLabel purchasedLabel, JLabel stageLabel, JLabel moneyLbl) {
        this(strengthLabel, hpLabel, purchasedLabel);
        this.stageStatsLabel = stageLabel;
        this.moneyLabel = moneyLbl;
        updateStatusLabels();
    }

    // Buttons controlled by panel for enable/disable
    private JButton btnSpawn, btnDmg, btnHp, btnSpeed;

    void setButtons(JButton spawn, JButton dmg, JButton hp, JButton speed) {
        this.btnSpawn = spawn;
        this.btnDmg = dmg;
        this.btnHp = hp;
        this.btnSpeed = speed;
        updateButtonStates();
    }

    void updateButtonStates() {
        if (btnSpawn != null) {
            // spawn cost can scale with stage
            double stageMultiplier = 1.0 + (stage - 1) * 0.1;
            double computedSpawnCost = spawnCost * stageMultiplier;
            btnSpawn.setText(String.format("Spawn ($%.2f)", computedSpawnCost));
            btnSpawn.setEnabled(money >= computedSpawnCost);
        }
        if (btnDmg != null) {
            btnDmg.setText(String.format("Upgrade Damage ($%.2f)", dmgUpgradeCost));
            btnDmg.setEnabled(money >= dmgUpgradeCost);
        }
        if (btnHp != null) {
            btnHp.setText(String.format("Upgrade HP ($%.2f)", hpUpgradeCost));
            btnHp.setEnabled(money >= hpUpgradeCost);
        }
        if (btnSpeed != null) {
            btnSpeed.setText(String.format("Upgrade Speed ($%.2f)", speedUpgradeCost));
            btnSpeed.setEnabled(money >= speedUpgradeCost);
        }
    }

    void onResize() {
        repaint();
    }

    void spawnSquareAtCenter() {
        double stageMultiplier = 1.0 + (stage - 1) * 0.1;
        double computedSpawnCost = spawnCost * stageMultiplier;
        if (money < computedSpawnCost) return;
        money -= computedSpawnCost;
        squaresPurchased++;
        // increase spawn cost by 0.1% per purchase (multiplicative)
        spawnCost = baseSpawnCost * Math.pow(1.001, squaresPurchased);
    updateStatusLabels();
        int w = getWidth();
        int h = getHeight();
        int size = Math.max(8, squareBaseSize + (squareSize - 30));
        int half = size/2;
        Entity s = new Entity(w/2 - half, h/2 - half, size, size, squareMaxHP, squareDamage, squareBorder);
        s.speed = 2 + speedLevel;
        // give initial random velocity
        s.vx = rand.nextInt(3) - 1; // -1..1
        s.vy = rand.nextInt(3) - 1;
        if (s.vx == 0 && s.vy == 0) s.vx = 1;
        squares.add(s);
    }

    void spawnCircleRandom() {
        int w = Math.max(100, getWidth());
        int h = Math.max(100, getHeight());
        int x = rand.nextInt(Math.max(1, w - 30)) + 15;
        int y = rand.nextInt(Math.max(1, h - 120)) + 60; // leave UI space
        // size depends on circle strength
        int size = Math.min(80, 12 + circleMaxHP / 2);
        int border = Math.max(1, circleMaxHP / 10);
        Entity c = new Entity(x, y, size, size, circleMaxHP, 1 + stage/4, border);
        c.vx = rand.nextInt(3) - 1;
        c.vy = rand.nextInt(3) - 1;
        if (c.vx == 0 && c.vy == 0) c.vx = 1;
        circles.add(c);
    }

    private void scheduleNextPowerup() {
        int delay = 7000 + rand.nextInt(8000); // 7-15s
        if (powerupTimer != null) powerupTimer.stop();
        powerupTimer = new Timer(delay, e -> {
            spawnPowerupRandom();
            scheduleNextPowerup();
        });
        powerupTimer.setRepeats(false);
        powerupTimer.start();
    }

    void spawnPowerupRandom() {
        int w = Math.max(100, getWidth());
        int h = Math.max(100, getHeight());
        int size = 20;
        int x = rand.nextInt(Math.max(1, w - size - 30)) + 15;
        int y = rand.nextInt(Math.max(1, h - size - 120)) + 60;
        powerUps.add(new PowerUp(x, y, size));
    }

    void handleMouseClick(int mx, int my) {
        for (int i = powerUps.size() - 1; i >= 0; i--) {
            PowerUp p = powerUps.get(i);
            if (p.contains(mx, my)) {
                // collect
                powerUps.remove(i);
                double reward = 2.0 * Math.max(1, stage);
                money += reward;
                // grant immunity for 3 seconds
                grantImmunity(3000);
                updateStatusLabels();
                break;
            }
        }
    }

    void grantImmunity(int millis) {
        squaresImmune = true;
        if (immuneTimer != null) immuneTimer.stop();
        immuneTimer = new Timer(millis, e -> {
            squaresImmune = false;
            immuneTimer.stop();
            immuneTimer = null;
        });
        immuneTimer.setRepeats(false);
        immuneTimer.start();
    }

    void upgradeDamage() {
        if (money >= dmgUpgradeCost) {
            money -= dmgUpgradeCost;
            dmgUpgradeCost = Math.round(dmgUpgradeCost * upgradeScale * 100.0) / 100.0;
            squareDamage += 1;
            // increase size slightly for all existing and future squares
            squareSize += 4;
            for (Entity s : squares) {
                s.w += 2; s.h += 2; // gently grow existing
            }
            updateStatusLabels();
        }
    }

    void upgradeHP() {
        if (money >= hpUpgradeCost) {
            money -= hpUpgradeCost;
            hpUpgradeCost = Math.round(hpUpgradeCost * upgradeScale * 100.0) / 100.0;
            squareMaxHP += 2;
            // slower border growth proportional to borderGrowthRate
            squareBorder += Math.max(0, (int)Math.round(borderGrowthRate));
            for (Entity s : squares) {
                s.maxHp += 2;
                s.hp += 2;
                // increase border slowly
                s.border += Math.max(0, (int)Math.round(borderGrowthRate));
            }
            updateStatusLabels();
        }
    }

    void upgradeSpeed() {
        if (money >= speedUpgradeCost) {
            money -= speedUpgradeCost;
            speedUpgradeCost = Math.round(speedUpgradeCost * upgradeScale * 100.0) / 100.0;
            speedLevel += 1;
            for (Entity s : squares) {
                s.speed = 2 + speedLevel;
            }
            updateStatusLabels();
        }
    }

    @Override
    public void actionPerformed(ActionEvent e) {
        tick++;

        // decrement collision cooldowns so entities can change direction again after a short period
        for (Entity s : squares) if (s.collisionCooldown > 0) s.collisionCooldown--;
        for (Entity c : circles) if (c.collisionCooldown > 0) c.collisionCooldown--;

        // Movement behavior: when powerup active (squaresImmune), circles target each other and squares target circles.
        // Otherwise both travel randomly.
    if (squaresImmune) {
            // circles target other circles
            for (Entity c : circles) {
                // build targets excluding self
                List<Entity> others = new ArrayList<>();
                for (Entity o : circles) if (o != c) others.add(o);
                c.actTowards(others, circles);
            }
            // squares target circles
            for (Entity s : squares) s.actTowards(circles, squares);
        } else {
            // random wander for both
            for (Entity c : circles) c.wander(rand, getWidth(), getHeight());
            for (Entity s : squares) s.wander(rand, getWidth(), getHeight());
        }

        // Collision detection: if a circle overlaps a square, they exchange hits: attacker damages other, not self
        handleCollisions();

        checkLevelUp();

        // stage difficulty check: if squares can one-shot circle
        if (squareDamage >= circleMaxHP) {
            // double circle HP, increase damage, advance stage
            circleMaxHP *= 2;
            for (Entity c : circles) c.hp = Math.max(c.hp, circleMaxHP);
            for (Entity c : circles) c.damage = (int)Math.ceil(c.damage * 1.25);
            stage++;
            // change background color
            bgColor = new Color(rand.nextInt(200), rand.nextInt(200), rand.nextInt(200));
            setBackground(bgColor);
            // change circle color to a color not matching the background
            Color newCircleColor;
            do {
                newCircleColor = new Color(rand.nextInt(256), rand.nextInt(256), rand.nextInt(256));
            } while (colorsTooClose(newCircleColor, bgColor));
            circleColor = newCircleColor;

            // speed up spawns each stage (reduce interval by 15% but not below 300ms)
            spawnIntervalMillis = Math.max(300, (int)(spawnIntervalMillis * 0.85));
            if (spawnTimer != null) {
                spawnTimer.setDelay(spawnIntervalMillis);
                spawnTimer.setInitialDelay(spawnIntervalMillis);
                spawnTimer.restart();
            }
        }

        // remove dead entities and award money
        Iterator<Entity> it = circles.iterator();
        while (it.hasNext()) {
            Entity c = it.next();
            if (c.hp <= 0) {
                it.remove();
                score += 1;
                money += 1 * (1 + (level-1) * 0.01); // income increases per level percentage
                xp += 2;
                circlesDefeated++;
                // check stage progression by defeats
                if (circlesDefeated >= defeatsToAdvance) {
                    advanceStage();
                }
                updateStatusLabels();
            }
        }
        it = squares.iterator();
        while (it.hasNext()) {
            Entity s = it.next();
            if (s.hp <= 0) {
                it.remove();
            }
        }

        repaint();
        updateButtonStates();
    }

    void advanceStage() {
        circlesDefeated = 0;
        defeatsToAdvance = (int)(defeatsToAdvance * 1.5);
        // Make circles tougher and larger and increase their damage
        circleMaxHP = (int)Math.ceil(circleMaxHP * 1.5);
        for (Entity c : circles) {
            c.hp = Math.max(c.hp, circleMaxHP);
            c.maxHp = Math.max(c.maxHp, circleMaxHP);
            c.damage = (int)Math.ceil(c.damage * 1.25);
            int newSize = Math.min(100, 12 + circleMaxHP / 2);
            c.w = newSize; c.h = newSize;
            c.border = Math.max(1, circleMaxHP / 10);
        }
        stage++;
        // change background color
        bgColor = new Color(rand.nextInt(200), rand.nextInt(200), rand.nextInt(200));
        setBackground(bgColor);
        // change circle color to a color not matching the background
        Color newCircleColor;
        do {
            newCircleColor = new Color(rand.nextInt(256), rand.nextInt(256), rand.nextInt(256));
        } while (colorsTooClose(newCircleColor, bgColor));
        circleColor = newCircleColor;

        // speed up spawns each stage (reduce interval by 15% but not below 300ms)
        spawnIntervalMillis = Math.max(300, (int)(spawnIntervalMillis * 0.85));
        if (spawnTimer != null) {
            spawnTimer.setDelay(spawnIntervalMillis);
            spawnTimer.setInitialDelay(spawnIntervalMillis);
            spawnTimer.restart();
        }
        updateStatusLabels();
    }

    private void updateStatusLabels() {
        if (statusStrengthLabel != null) {
            statusStrengthLabel.setText(String.format("Strength: %d (cost $%.2f)", squareDamage, dmgUpgradeCost));
        }
        if (statusHPLabel != null) {
            statusHPLabel.setText(String.format("HP: %d (cost $%.2f)", squareMaxHP, hpUpgradeCost));
        }
        if (statusPurchasedLabel != null) {
            statusPurchasedLabel.setText(String.format("Purchased: %d (Cost: $%.2f)", squaresPurchased, spawnCost));
        }
        if (stageStatsLabel != null) {
            stageStatsLabel.setText(String.format("Stage %d — Circle HP: %d  Damage: %d  Until next: %d", stage, circleMaxHP, 1 + stage/4, defeatsToAdvance - circlesDefeated));
        }
        if (moneyLabel != null) {
            moneyLabel.setText(String.format("$%.2f", money));
        }
        updateButtonStates();
    }

    void handleCollisions() {
        // square <-> circle collisions
        for (Entity s : squares) {
            for (Entity c : circles) {
                if (s.intersects(c)) {
                    // s hits c
                    c.hp -= s.damage;
                    // c hits s unless squares are immune
                    if (!squaresImmune) s.hp -= c.damage;
                    // resolve elastic collision between s and c using mass = maxHp
                    if (s.collisionCooldown <= 0 || c.collisionCooldown <= 0) {
                        double m1 = Math.max(1, s.maxHp);
                        double m2 = Math.max(1, c.maxHp);
                        // difference vector
                        double dx = (c.x - s.x);
                        double dy = (c.y - s.y);
                        double dist2 = dx*dx + dy*dy;
                        if (dist2 == 0) dist2 = 1;
                        // projection of velocities onto collision normal
                        double v1n = (s.vx*dx + s.vy*dy) / dist2;
                        double v2n = (c.vx*dx + c.vy*dy) / dist2;
                        // compute new normal velocities (1D elastic)
                        double u1 = v1n;
                        double u2 = v2n;
                        double newV1n = (u1*(m1 - m2) + 2*m2*u2) / (m1 + m2);
                        double newV2n = (u2*(m2 - m1) + 2*m1*u1) / (m1 + m2);
                        // convert back to vx,vy by adding change along normal
                        double dn1 = newV1n - v1n;
                        double dn2 = newV2n - v2n;
                        s.vx += (int)Math.round(dn1 * dx);
                        s.vy += (int)Math.round(dn1 * dy);
                        c.vx += (int)Math.round(dn2 * dx);
                        c.vy += (int)Math.round(dn2 * dy);
                        // clamp velocities to avoid excessive speeds
                        s.vx = clamp(s.vx, -8, 8);
                        s.vy = clamp(s.vy, -8, 8);
                        c.vx = clamp(c.vx, -8, 8);
                        c.vy = clamp(c.vy, -8, 8);
                        s.collisionCooldown = 8;
                        c.collisionCooldown = 8;
                        // push apart to avoid overlap (simple resolution)
                        double dist = Math.sqrt(dist2);
                        double overlap = (Math.max(s.w, s.h)/2.0 + Math.max(c.w, c.h)/2.0) - dist/2.0;
                        if (overlap > 0 && dist > 0) {
                            double nx = dx / dist;
                            double ny = dy / dist;
                            int push = (int)Math.ceil(overlap / 2.0);
                            s.x -= (int)Math.round(nx * push);
                            s.y -= (int)Math.round(ny * push);
                            c.x += (int)Math.round(nx * push);
                            c.y += (int)Math.round(ny * push);
                        }
                    }
                }
            }
        }
        // circle <-> circle collisions: elastic resolution and separation
        for (int i = 0; i < circles.size(); i++) {
            for (int j = i+1; j < circles.size(); j++) {
                Entity a = circles.get(i);
                Entity b = circles.get(j);
                if (a.intersects(b)) {
                    // mutual damage (circles damage each other half)
                    a.hp -= Math.max(0, b.damage/2);
                    b.hp -= Math.max(0, a.damage/2);
                    if (a.collisionCooldown <= 0 || b.collisionCooldown <= 0) {
                        double m1 = Math.max(1, a.maxHp);
                        double m2 = Math.max(1, b.maxHp);
                        double dx = (b.x - a.x);
                        double dy = (b.y - a.y);
                        double dist2 = dx*dx + dy*dy;
                        if (dist2 == 0) dist2 = 1;
                        double v1n = (a.vx*dx + a.vy*dy) / dist2;
                        double v2n = (b.vx*dx + b.vy*dy) / dist2;
                        double newV1n = (v1n*(m1 - m2) + 2*m2*v2n) / (m1 + m2);
                        double newV2n = (v2n*(m2 - m1) + 2*m1*v1n) / (m1 + m2);
                        double dn1 = newV1n - v1n;
                        double dn2 = newV2n - v2n;
                        a.vx += (int)Math.round(dn1 * dx);
                        a.vy += (int)Math.round(dn1 * dy);
                        b.vx += (int)Math.round(dn2 * dx);
                        b.vy += (int)Math.round(dn2 * dy);
                        a.vx = clamp(a.vx, -8, 8);
                        a.vy = clamp(a.vy, -8, 8);
                        b.vx = clamp(b.vx, -8, 8);
                        b.vy = clamp(b.vy, -8, 8);
                        a.collisionCooldown = 8;
                        b.collisionCooldown = 8;
                        double dist = Math.sqrt(dist2);
                        double overlap = (Math.max(a.w, a.h)/2.0 + Math.max(b.w, b.h)/2.0) - dist/2.0;
                        if (overlap > 0 && dist > 0) {
                            double nx = dx / dist;
                            double ny = dy / dist;
                            int push = (int)Math.ceil(overlap / 2.0);
                            a.x -= (int)Math.round(nx * push);
                            a.y -= (int)Math.round(ny * push);
                            b.x += (int)Math.round(nx * push);
                            b.y += (int)Math.round(ny * push);
                        }
                    }
                }
            }
        }
    }

    void checkLevelUp() {
        if (xp >= xpToLevel) {
            xp -= xpToLevel;
            level++;
            xpToLevel = (int)(xpToLevel * 1.5);
            // increase income percentage per level: handled in money calculation
        }
    }

    int clamp(int v, int lo, int hi) {
        if (v < lo) return lo;
        if (v > hi) return hi;
        return v;
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g;
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        // draw squares
        for (Entity s : squares) {
            g2.setColor(Color.BLUE);
            g2.fillRect(s.x, s.y, s.w, s.h);

            // border thickness for squares
            g2.setStroke(new BasicStroke(s.border));
            g2.setColor(Color.BLACK);
            g2.drawRect(s.x, s.y, s.w, s.h);

            // health bar above
            int barW = s.w;
            int barH = 6;
            int bx = s.x;
            int by = s.y - barH - 4;
            g2.setColor(Color.DARK_GRAY);
            g2.fillRect(bx, by, barW, barH);
            int filled = (int)(barW * ((double)Math.max(0, s.hp) / s.maxHp));
            g2.setColor(Color.GREEN);
            g2.fillRect(bx, by, filled, barH);
            g2.setStroke(new BasicStroke(1));
        }

        // draw immunity overlay on squares when active
        if (squaresImmune) {
            g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.25f));
            g2.setColor(Color.GREEN);
            for (Entity s : squares) {
                g2.fillRect(s.x, s.y, s.w, s.h);
            }
            g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 1f));
        }

        // draw circles
        for (Entity c : circles) {
            g2.setColor(circleColor);
            g2.fillOval(c.x, c.y, c.w, c.h);

            // health bar above
            int barW = c.w;
            int barH = 6;
            int bx = c.x;
            int by = c.y - barH - 4;
            g2.setColor(Color.DARK_GRAY);
            g2.fillRect(bx, by, barW, barH);
            int filled = (int)(barW * ((double)Math.max(0, c.hp) / c.maxHp));
            g2.setColor(Color.GREEN);
            g2.fillRect(bx, by, filled, barH);
        }

        // draw power-ups (yellow triangles)
        for (PowerUp p : powerUps) {
            g2.setColor(Color.YELLOW);
            Polygon tri = new Polygon(new int[]{p.x, p.x + p.size/2, p.x + p.size}, new int[]{p.y + p.size, p.y, p.y + p.size}, 3);
            g2.fillPolygon(tri);
            g2.setColor(Color.ORANGE);
            g2.drawPolygon(tri);
        }

        // UI: top left - Level, XP bar, $ balance
    // HUD: top-left rounded translucent background for balance and upgrade costs
    int hudX = 10, hudY = 6, hudW = 220, hudH = 70;
    g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.6f));
    g2.setColor(new Color(30,30,30));
    g2.fillRoundRect(hudX, hudY, hudW, hudH, 12, 12);
    g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 1f));
    g2.setColor(Color.WHITE);
    // draw balance prominently
    g2.setFont(g2.getFont().deriveFont(18f));
    g2.drawString(String.format("$%.2f", money), hudX + 10, hudY + 22);
    g2.setFont(g2.getFont().deriveFont(12f));
    g2.drawString("Damage: $" + String.format("%.2f", dmgUpgradeCost), hudX + 10, hudY + 40);
    g2.drawString("HP: $" + String.format("%.2f", hpUpgradeCost), hudX + 110, hudY + 40);
    g2.drawString("Speed: $" + String.format("%.2f", speedUpgradeCost), hudX + 10, hudY + 58);

        // Score: top right
        String scoreS = "Score: " + score + "  Stage:" + stage;
        int sw = g2.getFontMetrics().stringWidth(scoreS);
        g2.drawString(scoreS, getWidth() - sw - 10, 20);
    }

    // return true if two colors are too similar (to avoid matching background & circle colors)
    boolean colorsTooClose(Color a, Color b) {
        int dr = a.getRed() - b.getRed();
        int dg = a.getGreen() - b.getGreen();
        int db = a.getBlue() - b.getBlue();
        double dist = Math.sqrt(dr*dr + dg*dg + db*db);
        return dist < 80; // threshold, tune if needed
    }
}

enum ShapeType { SQUARE, CIRCLE }

class PowerUp {
    int x, y, size;
    PowerUp(int x, int y, int size) { this.x = x; this.y = y; this.size = size; }
    boolean contains(int mx, int my) {
        // simple bounding box check
        return mx >= x && mx <= x + size && my >= y && my <= y + size;
    }
}

class Entity {
    int x, y, w, h;
    int hp;
    int maxHp;
    int damage;
    int border;
    int speed = 2;
    // previously stored shape type; removed because it's unused
    // persistent velocity for coasting movement
    int vx = 0;
    int vy = 0;
    // cooldown to avoid immediate repeated collision direction changes
    int collisionCooldown = 0;
    // very small trail: keep last 4 positions for translucent trail effect
    int[] trailX = new int[4];
    int[] trailY = new int[4];
    int trailPos = 0;

    Entity(int x, int y, int w, int h, int hp, int damage, int border) {
        this.x = x; this.y = y; this.w = w; this.h = h; this.hp = hp; this.maxHp = hp; this.damage = damage; this.border = border;
    }

    boolean intersects(Entity other) {
        Rectangle a = new Rectangle(x, y, w, h);
        Rectangle b = new Rectangle(other.x, other.y, other.w, other.h);
        return a.intersects(b);
    }

    void actTowards(List<Entity> targets, List<Entity> allies) {
        if (targets == null || targets.isEmpty()) return;
        Entity nearest = null;
        int best = Integer.MAX_VALUE;
        for (Entity t : targets) {
            int dx = (t.x - this.x);
            int dy = (t.y - this.y);
            int d = dx*dx + dy*dy;
            if (d < best) { best = d; nearest = t; }
        }
        if (nearest == null) return;
        int dx = nearest.x - this.x;
        int dy = nearest.y - this.y;
        int step = Math.max(1, this.speed);
        if (dx > 0) x += Math.min(step, dx);
        else if (dx < 0) x -= Math.min(step, -dx);
        if (dy > 0) y += Math.min(step, dy);
        else if (dy < 0) y -= Math.min(step, -dy);
    }

    void wander(Random rand, int panelW, int panelH) {
        // If velocity is zero, pick a random direction vector scaled by speed
        if (vx == 0 && vy == 0) {
            // pick random direction -1..1, normalize to speed
            int rx = rand.nextInt(21) - 10; // -10..10
            int ry = rand.nextInt(21) - 10;
            if (rx == 0 && ry == 0) rx = 1; // avoid zero vector
            // normalize approximately to current speed
            double len = Math.sqrt(rx*rx + ry*ry);
            vx = (int)Math.max(1, Math.round(rx / len * this.speed));
            vy = (int)Math.max(1, Math.round(ry / len * this.speed));
        }

        // move
        x += vx;
        y += vy;

        // record trail
        trailX[trailPos % trailX.length] = x;
        trailY[trailPos % trailY.length] = y;
        trailPos++;

        // bounce off walls (simple reflect) and pick new direction on bounce
        boolean bounced = false;
        if (x < 0) { x = 0; vx = -vx; bounced = true; }
        if (y < 60) { y = 60; vy = -vy; bounced = true; } // respect UI area
        if (x + w > panelW) { x = panelW - w; vx = -vx; bounced = true; }
        if (y + h > panelH) { y = panelH - h; vy = -vy; bounced = true; }

        if (bounced) {
            // slightly randomize new direction
            int jitterX = rand.nextInt(5) - 2;
            int jitterY = rand.nextInt(5) - 2;
            vx += jitterX;
            vy += jitterY;
            // clamp speed magnitude
            if (Math.abs(vx) > 6) vx = vx > 0 ? 6 : -6;
            if (Math.abs(vy) > 6) vy = vy > 0 ? 6 : -6;
            // reduce speed slightly on bounce for smoother motion
            vx = (int)Math.signum(vx) * Math.max(1, Math.abs(vx) - 1);
            vy = (int)Math.signum(vy) * Math.max(1, Math.abs(vy) - 1);
            // set cooldown so immediate repeated collisions are avoided
            collisionCooldown = 6; // ticks
        }
    }
}

