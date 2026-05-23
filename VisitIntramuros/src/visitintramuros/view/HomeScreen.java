package visitintramuros.view;

import javax.swing.*;
import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;

/**
 * HomeScreen — Swing Home / Title Screen matching the PDF wireframe.
 * Background: real photo blended with dark green overlay.
 * Shows: NU badge, "Visit Intramuros" title, subtitle, "Explore" button.
 */
public class HomeScreen extends JPanel {

    private static final Color DARK_GREEN  = new Color(26,  46,  26);
    private static final Color GOLD        = new Color(200, 169, 110);
    private static final Color CREAM       = new Color(240, 230, 200);
    private static final Color CREAM_FAINT = new Color(240, 230, 200, 60);

    private final JFrame frame;
    private BufferedImage bgImage;

    public HomeScreen(JFrame frame) {
        this.frame = frame;
        setLayout(new GridBagLayout());
        setBackground(DARK_GREEN);
        loadBackgroundImage();
        buildUI();
    }

    /**
     * Loads the background image from the images/ folder.
     * Falls back to plain dark green if the file is not found.
     */
    private void loadBackgroundImage() {
        File imgFile = new File("images/manila_cathedral_bg.jpg");
        if (!imgFile.exists()) {
            imgFile = new File("images/manila_cathedral_bg.png");
        }
        if (imgFile.exists()) {
            try {
                bgImage = ImageIO.read(imgFile);
            } catch (IOException e) {
                bgImage = null;
            }
        }
    }

    private void buildUI() {
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx = 0; gbc.gridy = 0;
        gbc.insets = new Insets(0, 0, 10, 0);
        gbc.anchor = GridBagConstraints.CENTER;

        // NU Manila badge
        JLabel badge = new JLabel("NATIONAL UNIVERSITY  ·  MANILA");
        badge.setFont(new Font("SansSerif", Font.PLAIN, 10));
        badge.setForeground(GOLD);
        badge.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(GOLD, 1, true),
            BorderFactory.createEmptyBorder(4, 14, 4, 14)
        ));
        add(badge, gbc);

        // "Visit" label
        gbc.gridy++;
        gbc.insets = new Insets(18, 0, 0, 0);
        JLabel visitLabel = new JLabel("Visit", SwingConstants.CENTER);
        visitLabel.setFont(new Font("Serif", Font.PLAIN, 58));
        visitLabel.setForeground(CREAM);
        add(visitLabel, gbc);

        // "Intramuros" label
        gbc.gridy++;
        gbc.insets = new Insets(-10, 0, 0, 0);
        JLabel intraLabel = new JLabel("Intramuros", SwingConstants.CENTER);
        intraLabel.setFont(new Font("Serif", Font.BOLD, 58));
        intraLabel.setForeground(GOLD);
        add(intraLabel, gbc);

        // Subtitle
        gbc.gridy++;
        gbc.insets = new Insets(10, 0, 0, 0);
        JLabel sub = new JLabel("Cultural Navigation  ·  Heritage Discovery", SwingConstants.CENTER);
        sub.setFont(new Font("SansSerif", Font.PLAIN, 12));
        sub.setForeground(new Color(240, 230, 200, 180));
        add(sub, gbc);

        // Explore button
        gbc.gridy++;
        gbc.insets = new Insets(30, 0, 0, 0);
        JButton exploreBtn = new JButton("▶   Explore the Walled City") {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(getModel().isRollover()
                    ? new Color(212, 184, 122) : GOLD);
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 8, 8);
                g2.dispose();
                super.paintComponent(g);
            }
        };
        exploreBtn.setFont(new Font("SansSerif", Font.BOLD, 14));
        exploreBtn.setForeground(DARK_GREEN);
        exploreBtn.setOpaque(false);
        exploreBtn.setContentAreaFilled(false);
        exploreBtn.setBorderPainted(false);
        exploreBtn.setFocusPainted(false);
        exploreBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        exploreBtn.setPreferredSize(new Dimension(280, 46));
        exploreBtn.addActionListener(e -> {
            frame.setContentPane(new MainAppScreen(frame));
            frame.revalidate();
            frame.repaint();
        });
        add(exploreBtn, gbc);
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
            RenderingHints.VALUE_ANTIALIAS_ON);

        // ── Background image (scaled to fill the screen) ──
        if (bgImage != null) {
            int iw = bgImage.getWidth();
            int ih = bgImage.getHeight();
            double scale = Math.max(
                (double) getWidth()  / iw,
                (double) getHeight() / ih
            );
            int drawW = (int) (iw * scale);
            int drawH = (int) (ih * scale);
            int drawX = (getWidth()  - drawW) / 2;
            int drawY = (getHeight() - drawH) / 2;
            g2.drawImage(bgImage, drawX, drawY, drawW, drawH, null);
        }

        // ── Dark green blend overlay ──
        g2.setColor(new Color(26, 46, 26, 185));
        g2.fillRect(0, 0, getWidth(), getHeight());

        // Top gradient fade
        GradientPaint topFade = new GradientPaint(
            0, 0, new Color(26, 46, 26, 220),
            0, getHeight() * 0.35f, new Color(26, 46, 26, 80)
        );
        g2.setPaint(topFade);
        g2.fillRect(0, 0, getWidth(), (int)(getHeight() * 0.35));

        // Bottom gradient fade
        GradientPaint bottomFade = new GradientPaint(
            0, getHeight() * 0.65f, new Color(26, 46, 26, 80),
            0, getHeight(), new Color(26, 46, 26, 230)
        );
        g2.setPaint(bottomFade);
        g2.fillRect(0, (int)(getHeight() * 0.65), getWidth(), getHeight());

        // ── Cross pattern overlay ──
        g2.setColor(CREAM_FAINT);
        g2.setStroke(new BasicStroke(0.5f));
        int step = 40;
        for (int x = 0; x < getWidth(); x += step) {
            for (int y = 0; y < getHeight(); y += step) {
                g2.drawLine(x - 8, y, x + 8, y);
                g2.drawLine(x, y - 8, x, y + 8);
                g2.fillOval(x - 2, y - 2, 4, 4);
            }
        }

        // ── Footer text ──
        g2.setColor(new Color(240, 230, 200, 80));
        g2.setFont(new Font("SansSerif", Font.PLAIN, 10));
        FontMetrics fm = g2.getFontMetrics();
        String footer = "© VisitIntramuros  ·  BSIT Group 3  ·  National University Manila";
        g2.drawString(footer,
            (getWidth() - fm.stringWidth(footer)) / 2,
            getHeight() - 14
        );

        g2.dispose();
    }
}