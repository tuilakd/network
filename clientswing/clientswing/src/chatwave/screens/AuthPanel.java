package chatwave.screens;

import chatwave.core.*;
import chatwave.core.Models.Account;
import chatwave.ui.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.prefs.Preferences;
import javax.swing.*;

/** Màn hình đăng nhập / đăng ký (3 chế độ: LAN, Online, Demo + tự dò server LAN). */
public class AuthPanel extends JPanel {
    private static final int MODE_LAN = 0, MODE_ONLINE = 1, MODE_DEMO = 2;
    private static final String DEFAULT_LAN_URL = "http://localhost:8080";
    // Thay bằng URL Render của bạn sau khi deploy xong
    private static final String DEFAULT_ONLINE_URL = "https://your-chatwave.onrender.com";

    private final Nav nav;
    private final Preferences prefs = Preferences.userNodeForPackage(AuthPanel.class);
    private final SegTabs tabs = new SegTabs("Đăng nhập", "Đăng ký");
    private final SegTabs modeTabs = new SegTabs("LAN", "Online", "Demo");
    private final FField user = new FField("Tên đăng nhập hoặc email", Icons.USER, false);
    private final FField email = new FField("Email", Icons.MAIL, false);
    private final FField pass = new FField("Mật khẩu", Icons.LOCK, true);
    private final FField pass2 = new FField("Nhập lại mật khẩu", Icons.LOCK, true);
    private final FField server = new FField("Địa chỉ server (http://192.168.x.x:8080)", Icons.SETTINGS, false);
    private final FButton findLanBtn;
    private final JPanel serverRow = new JPanel(new BorderLayout(8, 0));
    private final JLabel lanStatus = new JLabel(" ");
    private final FButton go;
    private final JLabel msg = new JLabel(" ");
    private final Card card = new Card(30);
    private JLabel forgot;
    private JPanel forgotRow;
    private int currentMode = MODE_LAN;
    private boolean scanningLan = false;

    // Cache ảnh nền (kích thước theo pixel thật của màn hình)
    private BufferedImage bgCache;
    private int cachedPW = -1, cachedPH = -1;
    private double cachedScale = -1;
    private boolean cachedDark;

    public AuthPanel(Nav nav) {
        this.nav = nav;
        setLayout(new BorderLayout());
        setOpaque(true);

        // Khôi phục chế độ đã dùng lần trước (mặc định LAN)
        int savedMode = prefs.getInt("mode", prefs.getBoolean("demo", false) ? MODE_DEMO : MODE_LAN);
        if (savedMode < MODE_LAN || savedMode > MODE_DEMO) savedMode = MODE_LAN;
        currentMode = savedMode;

        user.setText(prefs.get("user", ""));
        go = new FButton("Đăng nhập", Icons.CHECK, FButton.Kind.PRIMARY, new Runnable() { public void run() { submit(); } });
        go.setPreferredSize(new Dimension(340, 46));

        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        BrandLogo logo = new BrandLogo(60);
        logo.setAlignmentX(0.5f);
        card.add(logo);
        card.add(Box.createVerticalStrut(14));
        card.add(centerLabel("ChatWave", Theme.font(Font.BOLD, 26f), false));
        card.add(Box.createVerticalStrut(2));
        card.add(centerLabel("Nhắn tin nhanh, gọn và đẹp", Theme.font(Font.PLAIN, 14f), true));
        card.add(Box.createVerticalStrut(20));

        tabs.setAlignmentX(0.5f);
        tabs.setPreferredSize(new Dimension(340, 40));
        tabs.setMaximumSize(new Dimension(340, 40));
        card.add(tabs);
        card.add(Box.createVerticalStrut(16));

        for (FField f : new FField[]{user, email, pass, pass2}) {
            f.setPreferredSize(new Dimension(340, 46));
            f.setMaximumSize(new Dimension(340, 46));
            f.setAlignmentX(0.5f);
            card.add(f);
            card.add(Box.createVerticalStrut(10));
        }
        email.setVisible(false); pass2.setVisible(false);

        forgot = new JLabel("Quên mật khẩu?") {
            @Override public Color getForeground() { return Theme.accent(); }
        };
        forgot.setFont(Theme.font(Font.BOLD, 13f));
        forgot.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        forgot.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override public void mousePressed(java.awt.event.MouseEvent e) { openForgot(); }
        });
        JPanel fp = new JPanel(new FlowLayout(FlowLayout.RIGHT, 2, 0));
        fp.setOpaque(false);
        fp.add(forgot);
        fp.setPreferredSize(new Dimension(340, 20));
        fp.setMaximumSize(new Dimension(340, 20));
        fp.setAlignmentX(0.5f);
        forgotRow = fp;
        card.add(fp);
        card.add(Box.createVerticalStrut(4));

        msg.setFont(Theme.font(Font.PLAIN, 13f));
        msg.setAlignmentX(0.5f);
        card.add(msg);
        card.add(Box.createVerticalStrut(6));

        go.setAlignmentX(0.5f);
        go.setMaximumSize(new Dimension(340, 46));
        card.add(go);
        card.add(Box.createVerticalStrut(16));

        // 3 tab chọn chế độ kết nối: LAN | Online | Demo
        modeTabs.setAlignmentX(0.5f);
        modeTabs.setPreferredSize(new Dimension(340, 38));
        modeTabs.setMaximumSize(new Dimension(340, 38));
        card.add(modeTabs);
        card.add(Box.createVerticalStrut(10));

        // Hàng ô nhập URL + nút Tìm lại (chỉ hiện ở LAN)
        findLanBtn = FButton.icon(Icons.SEARCH, "Tìm server LAN", new Runnable() {
            public void run() { discoverLan(); }
        });
        findLanBtn.setPreferredSize(new Dimension(46, 46));
        serverRow.setOpaque(false);
        serverRow.setPreferredSize(new Dimension(340, 46));
        serverRow.setMaximumSize(new Dimension(340, 46));
        serverRow.setAlignmentX(0.5f);
        server.setPreferredSize(new Dimension(286, 46));
        serverRow.add(server, BorderLayout.CENTER);
        serverRow.add(findLanBtn, BorderLayout.EAST);
        card.add(serverRow);
        card.add(Box.createVerticalStrut(6));

        lanStatus.setFont(Theme.font(Font.PLAIN, 12f));
        lanStatus.setAlignmentX(0.5f);
        lanStatus.setPreferredSize(new Dimension(340, 18));
        lanStatus.setMaximumSize(new Dimension(340, 18));
        lanStatus.setHorizontalAlignment(SwingConstants.CENTER);
        card.add(lanStatus);

        modeTabs.setListener(new SegTabs.Listener() {
            public void changed(int i) {
                applyMode(i, true);
            }
        });

        tabs.setListener(new SegTabs.Listener() {
            public void changed(int i) {
                boolean reg = i == 1;
                email.setVisible(reg); pass2.setVisible(reg);
                forgotRow.setVisible(!reg);
                user.setPlaceholder(reg ? "Tên đăng nhập" : "Tên đăng nhập hoặc email");
                go.setText(reg ? "Tạo tài khoản" : "Đăng nhập");
                setMsg(" ", false);
                card.revalidate(); AuthPanel.this.revalidate(); repaint();
            }
        });

        java.awt.event.ActionListener enter = new java.awt.event.ActionListener() { public void actionPerformed(java.awt.event.ActionEvent e) { submit(); } };
        user.addActionListener(enter); pass.addActionListener(enter); pass2.addActionListener(enter); email.addActionListener(enter);

        // Áp dụng chế độ ban đầu
        modeTabs.setSelected(currentMode);
        applyMode(currentMode, currentMode == MODE_LAN);

        card.setMinimumSize(card.getPreferredSize());
        Page page = new Page(new GridBagLayout());
        page.add(card);
        JScrollPane sp = ModernScroll.wrap(page);
        sp.setOpaque(false);
        sp.getViewport().setOpaque(false);
        sp.getViewport().setScrollMode(JViewport.SIMPLE_SCROLL_MODE);
        add(sp, BorderLayout.CENTER);
    }

    private void applyMode(int mode, boolean autoScanLan) {
        currentMode = mode;
        prefs.putInt("mode", mode);
        if (mode == MODE_DEMO) {
            serverRow.setVisible(false);
            lanStatus.setVisible(true);
            setLanStatus("Chế độ demo chạy dữ liệu giả lập (không cần server)", Theme.muted());
        } else if (mode == MODE_ONLINE) {
            serverRow.setVisible(true);
            findLanBtn.setVisible(false);
            server.setPlaceholder("URL server Online (https://...)");
            server.setText(prefs.get("onlineServer", DEFAULT_ONLINE_URL));
            lanStatus.setVisible(true);
            setLanStatus("Kết nối Internet qua server đã deploy", Theme.muted());
        } else {
            serverRow.setVisible(true);
            findLanBtn.setVisible(true);
            server.setPlaceholder("Địa chỉ server LAN (http://192.168.x.x:8080)");
            server.setText(prefs.get("lanServer", prefs.get("server", DEFAULT_LAN_URL)));
            lanStatus.setVisible(true);
            if (autoScanLan) {
                discoverLan();
            } else {
                setLanStatus("Nhấn biểu tượng kính lúp để tự tìm server LAN", Theme.muted());
            }
        }
        card.revalidate();
        AuthPanel.this.revalidate();
        repaint();
    }

    private void discoverLan() {
        if (scanningLan) return;
        scanningLan = true;
        setLanStatus("Đang tìm server LAN...", Theme.muted());
        Async.run(new java.util.concurrent.Callable<String>() {
            public String call() {
                return LanFinder.discover(1200);
            }
        }, new Async.Ok<String>() {
            public void accept(String found) {
                scanningLan = false;
                if (currentMode != MODE_LAN) return;
                if (found != null && !found.isEmpty()) {
                    server.setText(found);
                    prefs.put("lanServer", found);
                    setLanStatus("Đã tìm thấy server LAN: " + found, Theme.ok());
                } else {
                    setLanStatus("Chưa thấy server LAN — kiểm tra Wi-Fi/Firewall hoặc nhập IP", Theme.danger());
                }
            }
        }, new Async.Fail() {
            public void accept(Exception e) {
                scanningLan = false;
                if (currentMode == MODE_LAN) {
                    setLanStatus("Chưa thấy server LAN — hãy nhập IP thủ công", Theme.danger());
                }
            }
        });
    }

    private void setLanStatus(String text, Color color) {
        lanStatus.setText(text == null || text.isEmpty() ? " " : text);
        lanStatus.setForeground(color);
    }

    /** Trang chứa thẻ đăng nhập: luôn rộng bằng cửa sổ, cao tối thiểu bằng nội dung (thấp hơn thì hiện thanh cuộn). */
    private static final class Page extends JPanel implements Scrollable {
        Page(LayoutManager lm) { super(lm); setOpaque(false); }
        public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
        public int getScrollableUnitIncrement(Rectangle r, int o, int d) { return 24; }
        public int getScrollableBlockIncrement(Rectangle r, int o, int d) { return 120; }
        public boolean getScrollableTracksViewportWidth() { return true; }
        public boolean getScrollableTracksViewportHeight() {
            return getParent() instanceof JViewport && getParent().getHeight() >= getPreferredSize().height;
        }
    }

    private JLabel centerLabel(String t, Font f, final boolean muted) {
        JLabel l = new JLabel(t) {
            @Override public Color getForeground() { return muted ? Theme.muted() : Theme.text(); }
        };
        l.setFont(f);
        l.setAlignmentX(0.5f);
        return l;
    }

    private String resolveUrl() {
        String raw = server.getText().trim();
        if (!raw.isEmpty()) return raw;
        return currentMode == MODE_ONLINE ? DEFAULT_ONLINE_URL : DEFAULT_LAN_URL;
    }

    private void openForgot() {
        boolean useDemo = currentMode == MODE_DEMO;
        Backend b = useDemo ? new DemoBackend() : new RemoteBackend(resolveUrl());
        ForgotDialog.show(nav.overlay(), b, useDemo, user.getText().contains("@") ? user.getText().trim() : "");
    }

    private void setMsg(String t, boolean err) {
        msg.setText(t.isEmpty() ? " " : t);
        msg.setForeground(err ? Theme.danger() : Theme.ok());
    }

    private void submit() {
        final boolean reg = tabs.getSelected() == 1;
        final String u = user.getText().trim(), p = pass.getText();
        if (u.isEmpty()) { user.flagError(); setMsg("Nhập tên đăng nhập", true); return; }
        if (p.isEmpty()) { pass.flagError(); setMsg("Nhập mật khẩu", true); return; }
        if (reg) {
            if (email.getText().trim().isEmpty() || !email.getText().contains("@")) { email.flagError(); setMsg("Email chưa hợp lệ", true); return; }
            if (!p.equals(pass2.getText())) { pass2.flagError(); setMsg("Mật khẩu nhập lại không khớp", true); return; }
        }
        final boolean useDemo = currentMode == MODE_DEMO;
        final String url = resolveUrl();
        prefs.putInt("mode", currentMode);
        prefs.putBoolean("demo", useDemo);
        prefs.put("server", url);
        if (currentMode == MODE_LAN) prefs.put("lanServer", url);
        if (currentMode == MODE_ONLINE) prefs.put("onlineServer", url);
        prefs.put("user", u);

        final Backend b = useDemo ? new DemoBackend() : new RemoteBackend(url);
        go.setLoading(true);
        setMsg(" ", false);
        Async.run(new java.util.concurrent.Callable<Account>() {
            public Account call() throws Exception {
                if (reg) b.register(u, email.getText().trim(), p);
                return b.login(u, p);
            }
        }, new Async.Ok<Account>() {
            public void accept(Account a) {
                go.setLoading(false);
                Session.backend = b; Session.account = a;
                pass.setText(""); pass2.setText("");
                if (a.isAdmin()) nav.showAdmin(); else nav.showMain();
            }
        }, new Async.Fail() {
            public void accept(Exception e) {
                go.setLoading(false);
                setMsg(e.getMessage() == null ? "Có lỗi xảy ra" : e.getMessage(), true);
                card.revalidate();
                pass.flagError();
            }
        });
    }

    public void focusFirst() {
        SwingUtilities.invokeLater(new Runnable() { public void run() { (user.getText().isEmpty() ? user : pass).requestFocus(); } });
    }

    @Override protected void paintComponent(Graphics g0) {
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        Graphics2D g2 = (Graphics2D) g0;

        double sc = g2.getTransform().getScaleX();
        if (sc <= 0) sc = 1;
        int pw = (int) Math.ceil(w * sc), ph = (int) Math.ceil(h * sc);

        if (bgCache == null || cachedPW != pw || cachedPH != ph || cachedScale != sc || cachedDark != Theme.dark) {
            cachedPW = pw; cachedPH = ph; cachedScale = sc; cachedDark = Theme.dark;
            bgCache = new BufferedImage(pw, ph, BufferedImage.TYPE_INT_RGB);
            Graphics2D g = Gfx.g2(bgCache.createGraphics());
            g.scale(sc, sc);
            g.setPaint(new GradientPaint(0, 0, Theme.lerp(Theme.bg(), Theme.accent(), Theme.dark ? .10f : .16f), w, h, Theme.bg()));
            g.fillRect(0, 0, w, h);
            blob(g, w * 0.22f, h * 0.26f, 280, Theme.accent(), Theme.dark ? 50 : 70);
            blob(g, w * 0.80f, h * 0.78f, 340, new Color(0x6F9BEF), Theme.dark ? 40 : 60);
            blob(g, w * 0.72f, h * 0.16f, 200, new Color(0xF2A7B8), Theme.dark ? 28 : 55);
            g.dispose();
        }
        g2.drawImage(bgCache, 0, 0, w, h, null);
    }

    private void blob(Graphics2D g, float cx, float cy, float r, Color c, int a) {
        g.setPaint(new RadialGradientPaint(cx, cy, r, new float[]{0f, 1f}, new Color[]{Theme.alpha(c, a), Theme.alpha(c, 0)}));
        g.fill(new java.awt.geom.Ellipse2D.Float(cx - r, cy - r, r * 2, r * 2));
    }
}