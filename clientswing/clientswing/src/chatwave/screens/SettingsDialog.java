package chatwave.screens;

import chatwave.ui.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.File;
import javax.swing.*;

/** Hộp thoại Cài đặt: chế độ sáng/tối + đổi nền khung chat. */
public final class SettingsDialog {
    private SettingsDialog() { }

    private static final int COLS = 4, TW = 86, TH = 62, GAP = 10;

    /** Bảng chọn nền dạng lưới hình thu nhỏ. */
    private static final class Grid extends JComponent {
        private int hover = -1;
        private final float[] pop = new float[Wallpaper.COUNT];
        private final Anim.Tween[] tw = new Anim.Tween[Wallpaper.COUNT];
        private final Overlay ov;
        private final String conv;

        Grid(Overlay ov, String conv) {
            this.ov = ov;
            this.conv = conv;
            setOpaque(false);
            setToolTipText("");
            addMouseMotionListener(new MouseAdapter() {
                @Override public void mouseMoved(MouseEvent e) { setHover(hit(e.getX(), e.getY())); }
            });
            addMouseListener(new MouseAdapter() {
                @Override public void mouseExited(MouseEvent e) { setHover(-1); }
                @Override public void mousePressed(MouseEvent e) {
                    int i = hit(e.getX(), e.getY());
                    if (i >= 0) choose(i);
                }
            });
        }

        private final Wallpaper.Listener wl = new Wallpaper.Listener() { public void changed() { repaint(); } };
        @Override public void addNotify() { super.addNotify(); Wallpaper.addListener(wl); }
        @Override public void removeNotify() { Wallpaper.removeListener(wl); super.removeNotify(); }

        private void setHover(int i) {
            if (i == hover) return;
            if (hover >= 0) animate(hover, 0f);
            hover = i;
            if (hover >= 0) animate(hover, 1f);
            setCursor(Cursor.getPredefinedCursor(i >= 0 ? Cursor.HAND_CURSOR : Cursor.DEFAULT_CURSOR));
        }

        private void animate(final int i, final float to) {
            if (tw[i] != null) tw[i].cancel();
            final float from = pop[i];
            tw[i] = Anim.run(160, new Anim.Update() {
                public void apply(float t) { pop[i] = from + (to - from) * t; repaint(); }
            });
        }

        private int hit(int px, int py) {
            for (int i = 0; i < Wallpaper.COUNT; i++) {
                Rectangle r = cell(i);
                if (r.contains(px, py)) return i;
            }
            return -1;
        }

        private Rectangle cell(int i) {
            return new Rectangle((i % COLS) * (TW + GAP) + 3, (i / COLS) * (TH + 28 + GAP / 2) + 3, TW, TH);
        }

        private void choose(int i) {
            if (i == Wallpaper.CUSTOM) {
                JFileChooser fc = new JFileChooser();
                fc.setDialogTitle("Chọn ảnh làm nền");
                fc.setFileFilter(new javax.swing.filechooser.FileNameExtensionFilter("Ảnh (jpg, png, gif, bmp)", "jpg", "jpeg", "png", "gif", "bmp"));
                if (fc.showOpenDialog(SwingUtilities.getWindowAncestor(this)) == JFileChooser.APPROVE_OPTION) {
                    File f = fc.getSelectedFile();
                    if (!Wallpaper.setCustom(conv, f)) ov.toast("Không đọc được ảnh này", true);
                }
            } else {
                Wallpaper.select(conv, i);
            }
        }

        @Override public Dimension getPreferredSize() {
            int rows = (Wallpaper.COUNT + COLS - 1) / COLS;
            return new Dimension(COLS * (TW + GAP) - GAP + 6, rows * (TH + 28 + GAP / 2) + 4);
        }

        @Override public Dimension getMaximumSize() { return getPreferredSize(); }

        @Override public String getToolTipText(MouseEvent e) {
            int i = hit(e.getX(), e.getY());
            return i < 0 ? null : Wallpaper.NAMES[i];
        }

        @Override protected void paintComponent(Graphics g0) {
            Graphics2D g = Gfx.g2(g0);
            for (int i = 0; i < Wallpaper.COUNT; i++) {
                Rectangle r = cell(i);
                float p = pop[i];
                float grow = 2.5f * p;
                float x = r.x - grow, y = r.y - grow, w = r.width + grow * 2, h = r.height + grow * 2;
                Wallpaper.Config cfg = Wallpaper.effective(conv);
                boolean sel = cfg.index() == i;
                if (p > 0.01f) Gfx.shadow(g, x, y, w, h, 12, 8, 3);
                Wallpaper.paintThumb(g, Math.round(x), Math.round(y), Math.round(w), Math.round(h), i, 12, cfg);
                g.setColor(Theme.border());
                g.setStroke(new BasicStroke(1f));
                g.draw(Gfx.rr(x + .5f, y + .5f, w - 1, h - 1, 12));
                if (sel) {
                    g.setColor(Theme.accent());
                    g.setStroke(new BasicStroke(2.5f));
                    g.draw(Gfx.rr(r.x - 3, r.y - 3, r.width + 6, r.height + 6, 15));
                    g.setColor(Theme.accent());
                    g.fill(new java.awt.geom.Ellipse2D.Float(r.x + r.width - 20, r.y + 5, 16, 16));
                    Icons.CHECK.paint(g, r.x + r.width - 18, r.y + 7, 12, Theme.onAccent());
                }
                g.setFont(Theme.font(sel ? Font.BOLD : Font.PLAIN, 12f));
                g.setColor(sel ? Theme.accent() : Theme.muted());
                FontMetrics fm = g.getFontMetrics();
                String n = Wallpaper.NAMES[i];
                g.drawString(n, r.x + (r.width - fm.stringWidth(n)) / 2, r.y + r.height + 18);
            }
            g.dispose();
        }
    }

    private static JComponent row(String title, String sub, FSwitch sw) {
        final JPanel p = new JPanel(new BorderLayout(12, 0));
        p.setOpaque(false);
        JPanel texts = new JPanel();
        texts.setOpaque(false);
        texts.setLayout(new BoxLayout(texts, BoxLayout.Y_AXIS));
        Dialogs.Label a = new Dialogs.Label(title, Theme.font(Font.BOLD, 14f), false, false, 280);
        Dialogs.Label b = new Dialogs.Label(sub, Theme.font(Font.PLAIN, 12.5f), true, false, 280);
        a.setAlignmentX(0f);
        b.setAlignmentX(0f);
        texts.add(a);
        texts.add(b);
        p.add(texts, BorderLayout.CENTER);
        JPanel east = new JPanel(new GridBagLayout());
        east.setOpaque(false);
        east.add(sw);
        p.add(east, BorderLayout.EAST);
        p.setAlignmentX(0f);
        p.setMaximumSize(new Dimension(Integer.MAX_VALUE, 56));
        return p;
    }

    /**
     * @param afterTheme gọi sau khi người dùng đổi sáng/tối (để cập nhật biểu tượng ở nơi gọi)
     */
    public static void show(final Nav nav, final Runnable afterTheme) {
        final Overlay ov = nav.overlay();
        Card c = new Card(24);
        c.setLayout(new BoxLayout(c, BoxLayout.Y_AXIS));

        Dialogs.Label title = new Dialogs.Label("Cài đặt", Theme.font(Font.BOLD, 20f), false, false, 380);
        title.setAlignmentX(0f);
        c.add(title);
        c.add(Box.createVerticalStrut(16));

        Dialogs.Label s1 = new Dialogs.Label("Giao diện", Theme.font(Font.BOLD, 12f), true, false, 380);
        s1.setAlignmentX(0f);
        c.add(s1);
        c.add(Box.createVerticalStrut(6));
        FSwitch dark = new FSwitch(Theme.dark);
        dark.setListener(new FSwitch.Listener() {
            public void changed(boolean on) {
                if (on != Theme.dark) nav.toggleTheme();
                if (afterTheme != null) afterTheme.run();
            }
        });
        c.add(row("Chế độ tối", "Dịu mắt hơn khi dùng ban đêm", dark));
        c.add(Box.createVerticalStrut(14));

        Dialogs.Label s2 = new Dialogs.Label("Nền chung cho mọi cuộc trò chuyện", Theme.font(Font.BOLD, 12f), true, false, 380);
        s2.setAlignmentX(0f);
        c.add(s2);
        c.add(Box.createVerticalStrut(8));
        Grid grid = new Grid(ov, null);
        grid.setAlignmentX(0f);
        c.add(grid);
        c.add(Box.createVerticalStrut(6));

        FSwitch dim = new FSwitch(Wallpaper.effective(null).dimmed());
        dim.setListener(new FSwitch.Listener() {
            public void changed(boolean on) { Wallpaper.setDim(null, on); }
        });
        c.add(row("Làm tối nền", "Giúp chữ nổi bật hơn trên ảnh sáng", dim));
        c.add(Box.createVerticalStrut(18));

        JPanel bar = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        bar.setOpaque(false);
        bar.add(new FButton("Đặt lại nền", FButton.Kind.GHOST, new Runnable() {
            public void run() { Wallpaper.reset(null); ov.toast("Đã đặt lại nền mặc định", false); }
        }));
        bar.add(new FButton("Xong", FButton.Kind.PRIMARY, new Runnable() { public void run() { ov.close(); } }));
        bar.setAlignmentX(0f);
        bar.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));
        c.add(bar);
        ov.show(c);
    }

    /** Đổi chủ đề (nền) riêng cho một cuộc trò chuyện; không ảnh hưởng các chat khác hay giao diện chung. */
    public static void showChat(final Nav nav, final String conv, String name) {
        final Overlay ov = nav.overlay();
        Card c = new Card(24);
        c.setLayout(new BoxLayout(c, BoxLayout.Y_AXIS));
        Dialogs.Label title = new Dialogs.Label("Chủ đề cuộc trò chuyện", Theme.font(Font.BOLD, 20f), false, false, 380);
        title.setAlignmentX(0f);
        c.add(title);
        c.add(Box.createVerticalStrut(4));
        Dialogs.Label sub = new Dialogs.Label("Chỉ áp dụng cho cuộc trò chuyện với " + name, Theme.font(Font.PLAIN, 12.5f), true, false, 380);
        sub.setAlignmentX(0f);
        c.add(sub);
        c.add(Box.createVerticalStrut(14));
        Grid grid = new Grid(ov, conv);
        grid.setAlignmentX(0f);
        c.add(grid);
        c.add(Box.createVerticalStrut(6));
        FSwitch dim = new FSwitch(Wallpaper.effective(conv).dimmed());
        dim.setListener(new FSwitch.Listener() {
            public void changed(boolean on) { Wallpaper.setDim(conv, on); }
        });
        c.add(row("Làm tối nền", "Giúp chữ nổi bật hơn trên ảnh sáng", dim));
        c.add(Box.createVerticalStrut(18));
        JPanel bar = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        bar.setOpaque(false);
        bar.add(new FButton("Dùng nền chung", FButton.Kind.GHOST, new Runnable() {
            public void run() { Wallpaper.reset(conv); ov.toast("Đã quay về nền chung", false); }
        }));
        bar.add(new FButton("Xong", FButton.Kind.PRIMARY, new Runnable() { public void run() { ov.close(); } }));
        bar.setAlignmentX(0f);
        bar.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));
        c.add(bar);
        ov.show(c);
    }

    /** Hỏi xác nhận trước khi chuyển giao diện sáng/tối; xong gọi afterTheme (cập nhật biểu tượng). */
    public static void confirmTheme(final Nav nav, final Runnable afterTheme) {
        final boolean toDark = !Theme.dark;
        Dialogs.confirm(nav.overlay(),
                toDark ? "Chuyển sang giao diện tối?" : "Chuyển sang giao diện sáng?",
                "Toàn bộ ứng dụng sẽ đổi màu. Nền riêng của từng cuộc trò chuyện vẫn được giữ nguyên.",
                "Chuyển", "Hủy", false, new Runnable() {
                    public void run() {
                        nav.toggleTheme();
                        if (afterTheme != null) afterTheme.run();
                    }
                });
    }
}
