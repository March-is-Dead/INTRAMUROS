package visitintramuros.view;

import visitintramuros.controller.MapController;
import visitintramuros.model.Location;

import javax.imageio.ImageIO;
import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * MapPanel — Intramuros map with circular photo markers.
 * Clicking a marker opens a popup with:
 *   - Image 1 as the main photo
 *   - Full landmark details (name, category, description, coordinates)
 *   - Image 2 button for additional photo
 */
public class MapPanel extends JPanel {

    private static final Color DARK_GREEN  = new Color(26,  46,  26);
    private static final Color GOLD        = new Color(200, 169, 110);
    private static final Color CREAM       = new Color(240, 230, 200);
    private static final Color ROAD_COLOR  = new Color(255, 255, 248);
    private static final Color BLOCK_COLOR = new Color(210, 202, 185);
    private static final Color BLOCK_ALT   = new Color(196, 188, 170);
    private static final Color PARK_COLOR  = new Color(168, 200, 154);
    private static final Color WALL_COLOR  = new Color(150, 120,  70);
    private static final Color WATER_COLOR = new Color(160, 200, 220);
    private static final Color BORDER_COLOR = new Color(220, 215, 205);

    private final MapController      controller;
    private       Consumer<Location> onLocationSelected;
    private       Location           hoveredLocation;
    private       Location           selectedLocation;

    // Cached landmark photos
    private final Map<String, BufferedImage> img1Cache = new HashMap<>();
    private final Map<String, BufferedImage> img2Cache = new HashMap<>();

    // Zoom and pan
    private double zoom    = 1.0;
    private int    offsetX = 0;
    private int    offsetY = 0;
    private Point  dragStart;
    private int    dragOffX;
    private int    dragOffY;

    private static final int PIN_RADIUS = 22;

    private JFrame parentFrame;

    public MapPanel(MapController controller) {
        this.controller = controller;
        setBackground(new Color(232, 226, 212));
        setPreferredSize(new Dimension(700, 460));
        setCursor(Cursor.getPredefinedCursor(Cursor.CROSSHAIR_CURSOR));
        loadAllImages();
        setupMouseListeners();
        controller.loadMap();
        controller.displayMarkers();
    }

    public void setParentFrame(JFrame frame) {
        this.parentFrame = frame;
    }

    // ── Load images for all landmarks ────────────────────────

    private void loadAllImages() {
        for (Location loc : controller.getLocations()) {
            String key = getImageKey(loc.getName());
            BufferedImage i1 = tryLoad("images/" + key + "_1.jpg");
            if (i1 == null) i1 = tryLoad("images/" + key + "_1.png");
            if (i1 != null) img1Cache.put(loc.getName(), i1);

            BufferedImage i2 = tryLoad("images/" + key + "_2.jpg");
            if (i2 == null) i2 = tryLoad("images/" + key + "_2.png");
            if (i2 != null) img2Cache.put(loc.getName(), i2);
        }
    }

    private BufferedImage tryLoad(String path) {
        File f = new File(path);
        if (!f.exists()) return null;
        try { return ImageIO.read(f); }
        catch (IOException e) { return null; }
    }

    // ── Public API: open popup from info panel buttons ────────

    /**
     * Called by the Image 1 / Image 2 buttons in the bottom info panel.
     * Opens the same detail popup as clicking the map marker.
     */
    public void openDetailPopup(Location loc, int startImage) {
        if (loc == null) return;
        showDetailPopup(loc, startImage);
    }

    // ── Mouse listeners ───────────────────────────────────────

    private void setupMouseListeners() {
        addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                Point world = screenToWorld(e.getPoint());
                for (Location loc : controller.getLocations()) {
                    int dx = world.x - loc.getPinX();
                    int dy = world.y - loc.getPinY();
                    if (Math.sqrt(dx * dx + dy * dy) <= PIN_RADIUS + 4) {
                        selectedLocation = controller.selectLocationByName(loc.getName());
                        if (onLocationSelected != null && selectedLocation != null)
                            onLocationSelected.accept(selectedLocation);
                        // Open detail popup starting with Image 1
                        showDetailPopup(loc, 1);
                        repaint();
                        return;
                    }
                }
            }

            @Override
            public void mousePressed(MouseEvent e) {
                dragStart = e.getPoint();
                dragOffX  = offsetX;
                dragOffY  = offsetY;
                setCursor(Cursor.getPredefinedCursor(Cursor.MOVE_CURSOR));
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                dragStart = null;
                setCursor(Cursor.getPredefinedCursor(Cursor.CROSSHAIR_CURSOR));
            }
        });

        addMouseMotionListener(new MouseMotionAdapter() {
            @Override
            public void mouseMoved(MouseEvent e) {
                Point world = screenToWorld(e.getPoint());
                Location prev = hoveredLocation;
                hoveredLocation = null;
                for (Location loc : controller.getLocations()) {
                    int dx = world.x - loc.getPinX();
                    int dy = world.y - loc.getPinY();
                    if (Math.sqrt(dx * dx + dy * dy) <= PIN_RADIUS + 4) {
                        hoveredLocation = loc;
                        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
                        break;
                    }
                }
                if (hoveredLocation == null)
                    setCursor(Cursor.getPredefinedCursor(Cursor.CROSSHAIR_CURSOR));
                if (prev != hoveredLocation) repaint();
            }

            @Override
            public void mouseDragged(MouseEvent e) {
                if (dragStart != null) {
                    offsetX = dragOffX + (e.getX() - dragStart.x);
                    offsetY = dragOffY + (e.getY() - dragStart.y);
                    controller.navigateMap();
                    repaint();
                }
            }
        });

        addMouseWheelListener(e -> {
            double factor = e.getWheelRotation() < 0 ? 1.1 : 0.9;
            setZoom(zoom * factor);
        });
    }

    // ── Detail Popup ──────────────────────────────────────────

    /**
     * showDetailPopup() — the main popup window.
     * Shows Image 1 as the top photo by default.
     * Has an "Image 2" button for the second photo.
     *
     * Layout:
     *   [TOP]    — Image 1 fills the top half
     *   [BOTTOM] — Name, Category, Description, Coordinates
     *              + [ Image 2 ] button
     */
    private void showDetailPopup(Location loc, int startImage) {
    Frame owner = parentFrame != null ? parentFrame
        : (Frame) SwingUtilities.getWindowAncestor(this);
    JDialog dialog = new JDialog(owner, loc.getName(), true);
    dialog.setLayout(new BorderLayout(0, 0));
    dialog.getContentPane().setBackground(Color.WHITE);
    dialog.setSize(700, 560);
    dialog.setLocationRelativeTo(owner);

        // ── TOP: main photo (Image 1) ──
        JPanel photoPanel = new JPanel(new BorderLayout());
        photoPanel.setBackground(DARK_GREEN);
        photoPanel.setPreferredSize(new Dimension(700, 260));

        BufferedImage mainImg = startImage == 1
            ? img1Cache.get(loc.getName())
            : img2Cache.get(loc.getName());

        final BufferedImage[] currentImg = { mainImg };

        // The photo canvas — reused when switching images
        JPanel photoCanvas = new JPanel() {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                    RenderingHints.VALUE_INTERPOLATION_BILINEAR);

                if (currentImg[0] != null) {
                    // Scale to fill panel
                    int pw = getWidth(), ph = getHeight();
                    double scale = Math.max(
                        (double) pw / currentImg[0].getWidth(),
                        (double) ph / currentImg[0].getHeight()
                    );
                    int sw = (int)(currentImg[0].getWidth()  * scale);
                    int sh = (int)(currentImg[0].getHeight() * scale);
                    int sx = (pw - sw) / 2;
                    int sy = (ph - sh) / 2;
                    g2.drawImage(currentImg[0], sx, sy, sw, sh, null);

                    // Dark gradient at bottom
                    GradientPaint gp = new GradientPaint(
                        0, ph * 0.5f, new Color(0, 0, 0, 0),
                        0, ph,        new Color(0, 0, 0, 140)
                    );
                    g2.setPaint(gp);
                    g2.fillRect(0, 0, pw, ph);
                } else {
                    // Placeholder
                    g2.setColor(new Color(40, 65, 40));
                    g2.fillRect(0, 0, getWidth(), getHeight());
                    g2.setColor(new Color(200, 169, 110, 100));
                    g2.setFont(new Font("SansSerif", Font.PLAIN, 14));
                    String msg = "📷  Add image: images/" + getImageKey(loc.getName()) + "_1.jpg";
                    FontMetrics fm = g2.getFontMetrics();
                    g2.drawString(msg,
                        (getWidth() - fm.stringWidth(msg)) / 2,
                        getHeight() / 2);
                }
                g2.dispose();
            }
        };
        photoCanvas.setBackground(DARK_GREEN);
        photoPanel.add(photoCanvas, BorderLayout.CENTER);

        // ── BOTTOM: details + buttons ──
        JPanel detailPanel = new JPanel();
        detailPanel.setLayout(new BoxLayout(detailPanel, BoxLayout.Y_AXIS));
        detailPanel.setBackground(Color.WHITE);
        detailPanel.setBorder(BorderFactory.createEmptyBorder(16, 22, 16, 22));

        // Name row — name + Image 2 button side by side
        JPanel nameRow = new JPanel(new BorderLayout());
        nameRow.setOpaque(false);
        nameRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        nameRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 32));

        JLabel nameL = new JLabel(loc.getName());
        nameL.setFont(new Font("Serif", Font.BOLD, 20));
        nameL.setForeground(new Color(26, 46, 26));

        // Image 2 button — shows second photo in the popup
        JButton img2Btn = makeBtn("🖼  Image 2", new Color(240, 237, 230),
            new Color(80, 70, 55), BORDER_COLOR);
        img2Btn.addActionListener(e -> {
            BufferedImage img2 = img2Cache.get(loc.getName());
            if (img2 != null) {
                currentImg[0] = img2;
                photoCanvas.repaint();
                img2Btn.setEnabled(false);
                // Add "Image 1" button to go back
            } else {
                JOptionPane.showMessageDialog(dialog,
                    "Image 2 not found.\nExpected: images/"
                    + getImageKey(loc.getName()) + "_2.jpg",
                    "Image Not Found", JOptionPane.WARNING_MESSAGE);
            }
        });

        nameRow.add(nameL,    BorderLayout.WEST);
        nameRow.add(img2Btn,  BorderLayout.EAST);

        // Category
        JLabel catL = new JLabel(loc.getCategory().toUpperCase());
        catL.setFont(new Font("SansSerif", Font.BOLD, 10));
        catL.setForeground(GOLD);
        catL.setBorder(BorderFactory.createEmptyBorder(4, 0, 6, 0));
        catL.setAlignmentX(Component.LEFT_ALIGNMENT);

        // Description
        JTextArea descA = new JTextArea(loc.getDescription());
        descA.setFont(new Font("SansSerif", Font.PLAIN, 12));
        descA.setForeground(new Color(70, 60, 50));
        descA.setBackground(Color.WHITE);
        descA.setEditable(false);
        descA.setLineWrap(true);
        descA.setWrapStyleWord(true);
        descA.setAlignmentX(Component.LEFT_ALIGNMENT);
        descA.setMaximumSize(new Dimension(Integer.MAX_VALUE, 70));

        // Coordinates
        JLabel coordL = new JLabel("📍  " + loc.getCoordinates());
        coordL.setFont(new Font("SansSerif", Font.PLAIN, 11));
        coordL.setForeground(new Color(120, 100, 60));
        coordL.setBorder(BorderFactory.createEmptyBorder(8, 0, 12, 0));
        coordL.setAlignmentX(Component.LEFT_ALIGNMENT);

        // Bottom button row — Close
        JPanel btnRow = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        btnRow.setOpaque(false);
        btnRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        btnRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));

        JButton closeBtn = makeBtn("✕  Close", DARK_GREEN, GOLD, DARK_GREEN);
        closeBtn.addActionListener(e -> dialog.dispose());
        btnRow.add(closeBtn);

        detailPanel.add(nameRow);
        detailPanel.add(catL);
        detailPanel.add(descA);
        detailPanel.add(coordL);
        detailPanel.add(btnRow);

        dialog.add(photoPanel,   BorderLayout.CENTER);
        dialog.add(detailPanel,  BorderLayout.SOUTH);
        dialog.setVisible(true);
    }

    private JButton makeBtn(String text, Color bg, Color fg, Color border) {
        Color bgRef = bg;
        JButton btn = new JButton(text) {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(getModel().isRollover() ? bgRef.darker() : bgRef);
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 8, 8);
                g2.dispose();
                super.paintComponent(g);
            }
        };
        btn.setFont(new Font("SansSerif", Font.BOLD, 11));
        btn.setForeground(fg);
        btn.setOpaque(false);
        btn.setContentAreaFilled(false);
        btn.setBorderPainted(false);
        btn.setFocusPainted(false);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btn.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(border, 1, true),
            BorderFactory.createEmptyBorder(6, 14, 6, 14)
        ));
        return btn;
    }

    // ── Zoom / Pan / Navigate ─────────────────────────────────

    public void zoomIn()  { setZoom(zoom * 1.2); controller.zoomIn(); }
    public void zoomOut() { setZoom(zoom / 1.2); controller.zoomOut(); }

    public void navigateTo(Location loc) {
        zoom    = 2.2;
        offsetX = (int)(getWidth()  / 2 - loc.getPinX() * zoom);
        offsetY = (int)(getHeight() / 2 - loc.getPinY() * zoom);
        selectedLocation = loc;
        controller.navigateMap();
        repaint();
    }

    public void resetView() {
        zoom    = 1.0;
        offsetX = 0;
        offsetY = 0;
        selectedLocation = null;
        controller.resetView();
        repaint();
    }

    private void setZoom(double z) {
        zoom = Math.max(0.5, Math.min(3.5, z));
        repaint();
    }

    private Point screenToWorld(Point screen) {
        return new Point(
            (int)((screen.x - offsetX) / zoom),
            (int)((screen.y - offsetY) / zoom)
        );
    }

    public void setOnLocationSelected(Consumer<Location> listener) {
        this.onLocationSelected = listener;
    }

    // ── Painting ─────────────────────────────────────────────

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,      RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g2.translate(offsetX, offsetY);
        g2.scale(zoom, zoom);
        drawMap(g2);
        drawMarkers(g2);
        g2.dispose();
        drawHUD(g);
    }

    // ── Map ───────────────────────────────────────────────────

    private void drawMap(Graphics2D g2) {
        int W = 700, H = 460;
        g2.setColor(WATER_COLOR);
        g2.fillRect(0, 0, W, H);

        int[] wx = {80, 580, 600, 570, 200, 80, 60};
        int[] wy = {60,  60, 200, 400, 420, 380, 200};
        g2.setColor(new Color(232, 226, 212));
        g2.fillPolygon(wx, wy, wx.length);
        g2.setColor(WALL_COLOR);
        g2.setStroke(new BasicStroke(6f));
        g2.drawPolygon(wx, wy, wx.length);

        g2.setColor(ROAD_COLOR);
        g2.setStroke(new BasicStroke(7f));
        int[][] hStreets = {{90,510,120},{90,530,200},{90,540,290},{90,545,360}};
        for (int[] s : hStreets) g2.drawLine(s[0], s[2], s[1], s[2]);
        int[][] vStreets = {{110,390,120},{200,400,100},{300,410,100},{420,400,100},{510,390,100}};
        for (int[] s : vStreets) g2.drawLine(s[2], s[0], s[2], s[1]);

        g2.setStroke(new BasicStroke(1f));
        int[][][] blocks = {
            {{115,100},{85,115}},{{205,100},{85,115}},{{305,100},{90,115}},{{400,100},{85,115}},{{490,100},{75,115}},
            {{115,220},{85,65}}, {{205,220},{90,65}}, {{300,220},{95,65}}, {{400,220},{85,65}}, {{490,220},{75,65}},
            {{115,295},{85,60}}, {{205,295},{90,60}}, {{300,295},{95,60}}, {{400,295},{85,60}}, {{490,295},{70,60}},
            {{115,365},{85,50}}, {{205,365},{90,50}}, {{300,365},{95,50}}, {{400,365},{85,50}},
        };
        for (int[][] b : blocks) {
            g2.setColor(BLOCK_COLOR);
            g2.fillRect(b[0][0], b[0][1], b[1][0], b[1][1]);
            g2.setColor(BLOCK_ALT);
            g2.drawRect(b[0][0], b[0][1], b[1][0], b[1][1]);
        }

        g2.setColor(PARK_COLOR);
        g2.fillRoundRect(115, 100, 85, 115, 6, 6);
        g2.setColor(new Color(100, 140, 90));
        g2.setStroke(new BasicStroke(1.5f));
        g2.drawRoundRect(115, 100, 85, 115, 6, 6);
        g2.setColor(new Color(60, 100, 50, 160));
        g2.setFont(new Font("SansSerif", Font.ITALIC, 9));
        g2.drawString("Fort Santiago", 124, 155);
        g2.drawString("Heritage Park", 124, 166);

        g2.setColor(new Color(220, 215, 195));
        g2.fillRect(205, 185, 90, 65);
        g2.setColor(new Color(160, 150, 120));
        g2.setStroke(new BasicStroke(1f));
        g2.drawRect(205, 185, 90, 65);
        g2.setFont(new Font("SansSerif", Font.ITALIC, 9));
        g2.setColor(new Color(100, 90, 60));
        g2.drawString("Plaza Roma", 215, 220);

        drawCompass(g2, 640, 80);

        g2.setColor(new Color(80, 70, 50, 180));
        g2.setFont(new Font("SansSerif", Font.PLAIN, 9));
        g2.fillRect(95, 430, 100, 4);
        g2.drawString("≈ 500 m", 95, 443);
        g2.setFont(new Font("SansSerif", Font.BOLD, 9));
        g2.setColor(WALL_COLOR);
        g2.drawString("INTRAMUROS", 250, 50);
        g2.drawString("Walled City, Manila", 240, 62);
    }

    private void drawCompass(Graphics2D g2, int cx, int cy) {
        g2.setColor(new Color(255, 255, 255, 200));
        g2.fillOval(cx - 18, cy - 18, 36, 36);
        g2.setColor(new Color(150, 130, 90));
        g2.setStroke(new BasicStroke(1f));
        g2.drawOval(cx - 18, cy - 18, 36, 36);
        int[] nx = {cx, cx-5, cx+5};
        int[] ny = {cy-14, cy+2, cy+2};
        g2.setColor(DARK_GREEN);
        g2.fillPolygon(nx, ny, 3);
        int[] sx = {cx, cx-5, cx+5};
        int[] sy = {cy+14, cy-2, cy-2};
        g2.setColor(new Color(180, 160, 120));
        g2.fillPolygon(sx, sy, 3);
        g2.setFont(new Font("SansSerif", Font.BOLD, 8));
        g2.setColor(DARK_GREEN);
        g2.drawString("N", cx-3, cy-16);
    }

    // ── Markers ───────────────────────────────────────────────

    private void drawMarkers(Graphics2D g2) {
        for (Location loc : controller.getLocations()) {
            int x = loc.getPinX();
            int y = loc.getPinY();
            boolean isSelected = loc == selectedLocation;
            boolean isHovered  = loc == hoveredLocation;

            // Pulse ring
            if (isSelected || isHovered) {
                g2.setColor(new Color(200, 169, 110, 80));
                g2.setStroke(new BasicStroke(2.5f));
                g2.drawOval(x - PIN_RADIUS - 4, y - PIN_RADIUS - 4,
                    (PIN_RADIUS + 4) * 2, (PIN_RADIUS + 4) * 2);
            }

            // Outer border ring
            g2.setColor(isSelected ? GOLD : DARK_GREEN);
            g2.setStroke(new BasicStroke(3f));
            g2.drawOval(x - PIN_RADIUS, y - PIN_RADIUS,
                PIN_RADIUS * 2, PIN_RADIUS * 2);

            // Photo inside circle (Image 1)
            BufferedImage img = img1Cache.get(loc.getName());
            if (img != null) {
                Shape clip = new Ellipse2D.Float(
                    x - PIN_RADIUS + 2, y - PIN_RADIUS + 2,
                    (PIN_RADIUS - 2) * 2, (PIN_RADIUS - 2) * 2
                );
                g2.setClip(clip);
                int d = (PIN_RADIUS - 2) * 2;
                double scale = Math.max(
                    (double) d / img.getWidth(),
                    (double) d / img.getHeight()
                );
                int sw = (int)(img.getWidth()  * scale);
                int sh = (int)(img.getHeight() * scale);
                g2.drawImage(img, x - sw/2, y - sh/2, sw, sh, null);
                g2.setClip(null);

                if (isHovered || isSelected) {
                    g2.setColor(new Color(0, 0, 0, 55));
                    g2.fillOval(x - PIN_RADIUS + 2, y - PIN_RADIUS + 2,
                        (PIN_RADIUS - 2) * 2, (PIN_RADIUS - 2) * 2);
                }
            } else {
                // Fallback colored circle
                g2.setColor(isSelected ? GOLD : getCategoryColor(loc.getCategory()));
                g2.fillOval(x - PIN_RADIUS + 2, y - PIN_RADIUS + 2,
                    (PIN_RADIUS - 2) * 2, (PIN_RADIUS - 2) * 2);
                g2.setColor(DARK_GREEN);
                g2.setFont(new Font("SansSerif", Font.BOLD, 10));
                String sym = getCategorySymbol(loc.getCategory());
                FontMetrics fm = g2.getFontMetrics();
                g2.drawString(sym, x - fm.stringWidth(sym)/2, y + fm.getAscent()/2 - 1);
            }

            // Label below pin
            g2.setFont(new Font("SansSerif", Font.BOLD, 9));
            FontMetrics fm = g2.getFontMetrics();
            int lw = fm.stringWidth(loc.getName()) + 10;
            int lx = x - lw / 2;
            int ly = y + PIN_RADIUS + 4;
            g2.setColor(new Color(26, 46, 26, 210));
            g2.fillRoundRect(lx, ly, lw, 14, 4, 4);
            g2.setColor(CREAM);
            g2.drawString(loc.getName(), lx + 5, ly + 11);
        }
    }

    // ── HUD ───────────────────────────────────────────────────

    private void drawHUD(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        String zoomText = String.format("Zoom: %.0f%%", zoom * 100);
        g2.setFont(new Font("SansSerif", Font.PLAIN, 10));
        FontMetrics fm = g2.getFontMetrics();
        int zw = fm.stringWidth(zoomText) + 16;
        g2.setColor(new Color(255, 255, 255, 200));
        g2.fillRoundRect(getWidth() - zw - 8, getHeight() - 24, zw, 18, 6, 6);
        g2.setColor(new Color(80, 70, 50));
        g2.drawString(zoomText, getWidth() - zw - 1, getHeight() - 10);

        g2.setColor(new Color(255, 255, 255, 210));
        g2.fillRoundRect(8, 8, 180, 20, 6, 6);
        g2.setColor(new Color(58, 122, 42));
        g2.fillOval(16, 14, 7, 7);
        g2.setColor(new Color(60, 60, 60));
        g2.setFont(new Font("SansSerif", Font.PLAIN, 10));
        g2.drawString("Map loaded · 7 landmarks", 28, 22);

        g2.dispose();
    }

    // ── Helpers ───────────────────────────────────────────────

    private Color getCategoryColor(String cat) {
        switch (cat) {
            case "Historical": return GOLD;
            case "Church":     return new Color(126, 200, 160);
            case "Museum":     return new Color(184, 141, 224);
            case "Plaza":      return new Color(128, 184, 224);
            default:           return GOLD;
        }
    }

    private String getCategorySymbol(String cat) {
        switch (cat) {
            case "Historical": return "H";
            case "Church":     return "C";
            case "Museum":     return "M";
            case "Plaza":      return "P";
            default:           return "•";
        }
    }

    private String getImageKey(String name) {
        switch (name) {
            case "Fort Santiago":         return "fort_santiago";
            case "San Agustin Church":    return "san_agustin";
            case "Casa Manila":           return "casa_manila";
            case "Manila Cathedral":      return "manila_cathedral";
            case "Plaza Roma":            return "plaza_roma";
            case "Intramuros Walls":      return "intramuros_walls";
            case "Baluarte de San Diego": return "baluarte";
            default: return name.toLowerCase().replace(" ", "_");
        }
    }
}