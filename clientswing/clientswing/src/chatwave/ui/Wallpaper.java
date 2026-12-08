package chatwave.ui;

import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.prefs.Preferences;
import javax.imageio.ImageIO;

/**
 * Nền (hình nền) của khung chat. Có các mẫu vẽ bằng Java2D + ảnh tự chọn.
 * Lưu lựa chọn trong Preferences, thông báo cho các màn hình đang mở khi đổi.
 */
public final class Wallpaper {
    private Wallpaper() { }

    public static final String[] NAMES = {
        "Mặc định", "Ngọc", "Hoàng hôn", "Biển", "Tím mơ", "Hồng phấn", "Rừng",
        "Đêm sao", "Chấm bi", "Lưới", "Sóng", "Ảnh của tôi"
    };
    public static final int COUNT = NAMES.length;
    public static final int CUSTOM = COUNT - 1;

    // cặp màu gradient (sáng) cho các mẫu 1..7
    private static final int[][] GRAD = {
        {0, 0},
        {0xD9F2EE, 0xF1FAF8},
        {0xFFE3C8, 0xFFC8D8},
        {0xCDE8FF, 0xE6F6FF},
        {0xE4DAFF, 0xF6EEFF},
        {0xFFDDE8, 0xFFF1F5},
        {0xD5EBCB, 0xF0F8E6},
        {0x1B2845, 0x3B2F63},
    };

    public interface Listener { void changed(); }

    /** Cấu hình nền: dùng chung (mặc định) hoặc riêng cho một cuộc trò chuyện. */
    public static final class Config {
        int index;
        String path = "";
        boolean dim;
        BufferedImage img, scaled;
        int sw, sh;
        public int index() { return index; }
        public boolean dimmed() { return dim; }
        public boolean hasCustom() { return img != null; }
    }

    private static final Preferences P = Preferences.userNodeForPackage(Wallpaper.class);
    private static final List<Listener> LISTENERS = new ArrayList<Listener>();
    private static final java.util.Map<String, Config> CONVS = new java.util.HashMap<String, Config>();
    private static String user = "";
    private static Config global = new Config();

    private static int clamp(int i) { return i < 0 || i >= COUNT ? 0 : i; }
    private static String gk(String k) { return k + "." + user; }
    private static String ck(String conv, String k) { return "c" + k + "." + user + "." + conv; }

    public static void addListener(Listener l) { if (!LISTENERS.contains(l)) LISTENERS.add(l); }
    public static void removeListener(Listener l) { LISTENERS.remove(l); }
    private static void fire() { for (Listener l : new ArrayList<Listener>(LISTENERS)) l.changed(); }

    /** Chuyển sang cài đặt của tài khoản này (mỗi người một nền riêng, lưu trên máy). */
    public static void setUser(String name) {
        user = name == null ? "" : name.trim().toLowerCase();
        CONVS.clear();
        Config c = new Config();
        c.index = clamp(P.getInt(gk("wallpaper"), 0));
        c.path = P.get(gk("wallpaperPath"), "");
        c.dim = P.getBoolean(gk("wallpaperDim"), false);
        loadImg(c);
        if (c.index == CUSTOM && c.img == null) c.index = 0;
        global = c;
        fire();
    }

    /** conv = null: nền chung. Ngược lại: nền riêng của cuộc trò chuyện (null nếu chưa đặt riêng). */
    private static Config own(String conv) {
        if (conv == null) return global;
        if (CONVS.containsKey(conv)) return CONVS.get(conv);
        Config c = null;
        int idx = P.getInt(ck(conv, "i"), -1);
        if (idx >= 0) {
            c = new Config();
            c.index = clamp(idx);
            c.path = P.get(ck(conv, "p"), "");
            c.dim = P.getBoolean(ck(conv, "d"), false);
            loadImg(c);
            if (c.index == CUSTOM && c.img == null) c.index = 0;
        }
        CONVS.put(conv, c);
        return c;
    }

    /** Cấu hình đang áp dụng cho cuộc trò chuyện (riêng nếu có, không thì dùng chung). */
    public static Config effective(String conv) {
        Config c = own(conv);
        return c != null ? c : global;
    }

    public static boolean hasOwn(String conv) { return conv != null && own(conv) != null; }

    private static Config edit(String conv) {
        Config c = own(conv);
        if (c == null) { // bắt đầu từ nền chung
            c = new Config();
            c.index = global.index; c.path = global.path; c.dim = global.dim; c.img = global.img;
            CONVS.put(conv, c);
        }
        return c;
    }

    private static void save(String conv, Config c) {
        if (conv == null) {
            P.putInt(gk("wallpaper"), c.index);
            P.put(gk("wallpaperPath"), c.path);
            P.putBoolean(gk("wallpaperDim"), c.dim);
        } else {
            P.putInt(ck(conv, "i"), c.index);
            P.put(ck(conv, "p"), c.path);
            P.putBoolean(ck(conv, "d"), c.dim);
        }
        c.scaled = null;
        fire();
    }

    public static void select(String conv, int i) { Config c = edit(conv); c.index = clamp(i); save(conv, c); }
    public static void setDim(String conv, boolean v) { Config c = edit(conv); c.dim = v; save(conv, c); }

    /** Đưa về mặc định: nền chung -> "Mặc định"; cuộc trò chuyện -> bỏ nền riêng, dùng nền chung. */
    public static void reset(String conv) {
        if (conv == null) {
            global.index = 0; global.dim = false; save(null, global);
        } else {
            CONVS.put(conv, null);
            P.remove(ck(conv, "i")); P.remove(ck(conv, "p")); P.remove(ck(conv, "d"));
            fire();
        }
    }

    /** Đặt ảnh tự chọn; trả về false nếu không đọc được ảnh. */
    public static boolean setCustom(String conv, File f) {
        try {
            BufferedImage img = ImageIO.read(f);
            if (img == null) return false;
            Config c = edit(conv);
            c.img = downscale(img, 1920);
            c.path = f.getAbsolutePath();
            c.index = CUSTOM;
            save(conv, c);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private static void loadImg(Config c) {
        c.img = null;
        if (c.path == null || c.path.isEmpty()) return;
        try {
            File f = new File(c.path);
            if (f.isFile()) {
                BufferedImage img = ImageIO.read(f);
                if (img != null) c.img = downscale(img, 1920);
            }
        } catch (Exception ignored) { }
    }

    private static BufferedImage downscale(BufferedImage src, int max) {
        int w = src.getWidth(), h = src.getHeight();
        if (w <= max && h <= max) return src;
        double k = (double) max / Math.max(w, h);
        BufferedImage o = new BufferedImage((int) (w * k), (int) (h * k), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = o.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(src, 0, 0, o.getWidth(), o.getHeight(), null);
        g.dispose();
        return o;
    }

    /* ---------- vẽ ---------- */

    private static Color tone(int rgb) {
        Color c = new Color(rgb);
        // chế độ tối: kéo màu pastel về gần nền tối để không chói
        return Theme.dark ? Theme.lerp(c, Theme.bg(), 0.74f) : c;
    }

    /** Vẽ nền vào hình chữ nhật (x,y,w,h). */
    public static void paint(Graphics2D g0, int x, int y, int w, int h, Config cfg) {
        paint(g0, x, y, w, h, cfg.index, cfg, true);
    }

    public static void paint(Graphics2D g0, int x, int y, int w, int h, int idx, Config cfg, boolean withDim) {
        Graphics2D g = (Graphics2D) g0.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.clipRect(x, y, w, h);
        if (idx == 0) {
            g.setColor(Theme.surface());
            g.fillRect(x, y, w, h);
        } else if (idx == CUSTOM) {
            paintCustom(g, x, y, w, h, cfg);
        } else {
            int[] gc = GRAD[Math.min(idx, 7)];
            if (idx == 7) {
                // đêm sao: luôn tối, tối hơn nữa khi ở chế độ tối
                Color a = new Color(gc[0]), b = new Color(gc[1]);
                if (Theme.dark) { a = Theme.lerp(a, Color.BLACK, 0.35f); b = Theme.lerp(b, Color.BLACK, 0.35f); }
                g.setPaint(new GradientPaint(x, y, a, x + w * 0.6f, y + h, b));
                g.fillRect(x, y, w, h);
                stars(g, x, y, w, h);
            } else if (idx <= 6) {
                g.setPaint(new GradientPaint(x, y, tone(gc[0]), x + w * 0.7f, y + h, tone(gc[1])));
                g.fillRect(x, y, w, h);
                doodles(g, x, y, w, h, idx);
            }
            if (idx >= 8) pattern(g, x, y, w, h, idx);
        }
        if (idx >= 8 && idx != CUSTOM) { /* đã vẽ ở pattern */ }
        if (withDim && cfg != null && cfg.dim) {
            g.setColor(new Color(0, 0, 0, Theme.dark ? 70 : 38));
            g.fillRect(x, y, w, h);
        }
        g.dispose();
    }

    private static void paintCustom(Graphics2D g, int x, int y, int w, int h, Config c) {
        if (c == null || c.img == null || w <= 0 || h <= 0) {
            g.setColor(Theme.surface());
            g.fillRect(x, y, w, h);
            return;
        }
        if (c.scaled == null || c.sw != w || c.sh != h) {
            double k = Math.max((double) w / c.img.getWidth(), (double) h / c.img.getHeight());
            int iw = (int) Math.ceil(c.img.getWidth() * k), ih = (int) Math.ceil(c.img.getHeight() * k);
            BufferedImage o = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
            Graphics2D gg = o.createGraphics();
            gg.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            gg.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            gg.drawImage(c.img, (w - iw) / 2, (h - ih) / 2, iw, ih, null);
            gg.dispose();
            c.scaled = o;
            c.sw = w;
            c.sh = h;
        }
        g.drawImage(c.scaled, x, y, null);
        g.setColor(new Color(0, 0, 0, Theme.dark ? 90 : 14));
        g.fillRect(x, y, w, h);
    }

    private static void stars(Graphics2D g, int x, int y, int w, int h) {
        java.util.Random r = new java.util.Random(7);
        int n = Math.max(30, w * h / 6000);
        for (int i = 0; i < n; i++) {
            float sx = x + r.nextFloat() * w, sy = y + r.nextFloat() * h;
            float s = 0.8f + r.nextFloat() * 1.8f;
            g.setColor(new Color(255, 255, 255, 60 + r.nextInt(150)));
            g.fill(new Ellipse2D.Float(sx, sy, s, s));
        }
    }

    /** Hoa văn nhẹ phủ lên gradient: bong bóng, lá, sóng... */
    private static void doodles(Graphics2D g, int x, int y, int w, int h, int idx) {
        java.util.Random r = new java.util.Random(idx * 31L);
        Color base = Theme.dark ? new Color(255, 255, 255, 7) : new Color(255, 255, 255, 110);
        int n = Math.max(8, w * h / 26000);
        for (int i = 0; i < n; i++) {
            float cx = x + r.nextFloat() * w, cy = y + r.nextFloat() * h, s = 18 + r.nextFloat() * 54;
            g.setColor(base);
            g.fill(new Ellipse2D.Float(cx - s / 2, cy - s / 2, s, s));
        }
    }

    private static void pattern(Graphics2D g, int x, int y, int w, int h, int idx) {
        Color bg = Theme.dark ? Theme.lerp(Theme.surface(), Theme.bg(), 0.5f) : Theme.lerp(Theme.surface(), Theme.accentSoft(), 0.45f);
        g.setColor(bg);
        g.fillRect(x, y, w, h);
        Color ink = Theme.alpha(Theme.accent(), Theme.dark ? 34 : 46);
        g.setColor(ink);
        if (idx == 8) { // chấm bi
            int step = 24;
            for (int yy = y; yy < y + h + step; yy += step)
                for (int xx = x; xx < x + w + step; xx += step) {
                    int ox = ((yy - y) / step) % 2 == 0 ? 0 : step / 2;
                    g.fill(new Ellipse2D.Float(xx + ox - 2, yy - 2, 4, 4));
                }
        } else if (idx == 9) { // lưới
            g.setStroke(new BasicStroke(1f));
            for (int xx = x; xx < x + w; xx += 32) g.drawLine(xx, y, xx, y + h);
            for (int yy = y; yy < y + h; yy += 32) g.drawLine(x, yy, x + w, yy);
        } else if (idx == 10) { // sóng
            g.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            for (int yy = y + 10; yy < y + h + 20; yy += 26) {
                Path2D p = new Path2D.Float();
                p.moveTo(x, yy);
                for (int xx = x; xx <= x + w; xx += 4)
                    p.lineTo(xx, yy + Math.sin((xx - x) / 22.0 + yy / 40.0) * 6);
                g.draw(p);
            }
        }
    }

    /** Hình thu nhỏ cho bảng chọn (bo góc). custom = cấu hình có ảnh tự chọn để vẽ ô "Ảnh của tôi". */
    public static void paintThumb(Graphics2D g0, int x, int y, int w, int h, int idx, float radius, Config custom) {
        Graphics2D g = (Graphics2D) g0.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.clip(Gfx.rr(x, y, w, h, radius));
        BufferedImage ci = custom == null ? null : custom.img;
        if (idx == CUSTOM && ci == null) {
            g.setColor(Theme.surface2());
            g.fillRect(x, y, w, h);
            Icons.IMAGE.paint(g, x + w / 2f - 11, y + h / 2f - 11, 22, Theme.muted());
        } else if (idx == CUSTOM) {
            double k = Math.max((double) w / ci.getWidth(), (double) h / ci.getHeight());
            int iw = (int) Math.ceil(ci.getWidth() * k), ih = (int) Math.ceil(ci.getHeight() * k);
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.drawImage(ci, x + (w - iw) / 2, y + (h - ih) / 2, iw, ih, null);
        } else {
            paint(g, x, y, w, h, idx, null, false);
        }
        g.dispose();
    }
}
