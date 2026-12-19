package chatwave.screens;

import chatwave.core.*;
import chatwave.core.Models.*;
import chatwave.ui.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.List;
import javax.swing.*;

/** Trang quản trị: thống kê, quản lý người dùng, nhật ký request và lỗi. */
public class AdminPanel extends Bg {
    private final Nav nav;
    private final SegTabs tabs = new SegTabs("Người dùng", "Nhật ký request", "Nhật ký lỗi");
    private final DataTable users = new DataTable(new String[]{"ID", "Tên đăng nhập", "Email", "Quyền"}, new int[]{DataTable.MUTED, DataTable.TEXT, DataTable.MUTED, DataTable.STATUS}, new int[]{60, 220, 280, 100});
    private final DataTable reqLogs = new DataTable(new String[]{"Thời gian", "Method", "URL", "Người dùng", "IP", "Mã", "ms"}, new int[]{DataTable.MUTED, DataTable.METHOD, DataTable.TEXT, DataTable.TEXT, DataTable.MUTED, DataTable.STATUS, DataTable.MUTED}, new int[]{140, 90, 300, 130, 120, 70, 60});
    private final DataTable errLogs = new DataTable(new String[]{"Thời gian", "Mã", "Loại lỗi", "Thông báo", "Đường dẫn", "Người dùng"}, new int[]{DataTable.MUTED, DataTable.STATUS, DataTable.TEXT, DataTable.TEXT, DataTable.MUTED, DataTable.TEXT}, new int[]{140, 70, 160, 300, 200, 110});
    private final CardLayout cards = new CardLayout();
    private final JPanel tableHost = new JPanel(cards);
    private final FButton roleBtn, delBtn, cleanupBtn, refreshBtn;
    private final Stat sUsers = new Stat("Người dùng", Icons.USER), sReq = new Stat("Request gần đây", Icons.SHIELD), sErr = new Stat("Lỗi gần đây", Icons.INFO);
    private List<AdminUser> userData = new ArrayList<AdminUser>();
    private static final SimpleDateFormat FMT = new SimpleDateFormat("dd/MM HH:mm:ss");

    public AdminPanel(Nav nav) {
        super(Kind.BG, new BorderLayout());
        this.nav = nav;
        setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 0));

        Bg top = new Bg(Kind.SURFACE, null) {
            @Override protected void paintComponent(Graphics g0) {
                super.paintComponent(g0);
                Graphics2D g = Gfx.g2(g0);
                g.setColor(Theme.border());
                g.fillRect(0, getHeight() - 1, getWidth(), 1);
                BrandLogo.paintLogo(g, 24, 14, 40);
                g.setFont(Theme.font(Font.BOLD, 17f));
                g.setColor(Theme.text());
                g.drawString("ChatWave Admin", 76, 31);
                g.setFont(Theme.font(Font.PLAIN, 12.5f));
                g.setColor(Theme.muted());
                g.drawString("Xin chào, " + Session.me(), 76, 50);
                g.dispose();
            }
        };
        top.setPreferredSize(new Dimension(100, 68));
        final FButton chatBtn = new FButton("Vào phần nhắn tin", FButton.Kind.SOFT, new Runnable() {
            public void run() {
                AdminPanel.this.nav.showMain();
            }
        });
        final FButton theme = FButton.icon(Theme.dark ? Icons.SUN : Icons.MOON, "Sáng / tối", null);
        theme.setAction(new Runnable() {
            public void run() {
                SettingsDialog.confirmTheme(AdminPanel.this.nav, new Runnable() {
                    public void run() {
                        theme.setIcon(Theme.dark ? Icons.SUN : Icons.MOON);
                    }
                });
            }
        });
        final FButton out = new FButton("Đăng xuất", Icons.LOGOUT, FButton.Kind.SOFT, new Runnable() {
            public void run() {
                Dialogs.confirm(AdminPanel.this.nav.overlay(), "Đăng xuất", "Bạn có chắc chắn muốn đăng xuất?", "Đăng xuất", true, new Runnable() {
                    public void run() {
                        try { Session.backend.logout(); } catch (Exception ignored) { }
                        AdminPanel.this.nav.showAuth();
                    }
                });
            }
        });
        top.add(chatBtn); top.add(theme); top.add(out);
        top.addComponentListener(new java.awt.event.ComponentAdapter() {
            @Override public void componentResized(java.awt.event.ComponentEvent e) {
                int outX = top.getWidth() - 24 - 130;
                int themeX = outX - 8 - 40;
                int chatX = themeX - 8 - 170;
                chatBtn.setBounds(chatX, 14, 170, 40);
                theme.setBounds(themeX, 14, 40, 40);
                out.setBounds(outX, 14, 130, 40);
            }
        });
        add(top, BorderLayout.NORTH);

        JPanel center = new JPanel(new BorderLayout(0, 16));
        center.setOpaque(false);
        center.setBorder(BorderFactory.createEmptyBorder(22, 28, 24, 28));

        JPanel stats = new JPanel(new GridLayout(1, 3, 16, 0));
        stats.setOpaque(false);
        stats.add(sUsers); stats.add(sReq); stats.add(sErr);
        stats.setPreferredSize(new Dimension(100, 96));

        JPanel bar = new JPanel(new BorderLayout());
        bar.setOpaque(false);
        tabs.setPreferredSize(new Dimension(440, 40));
        bar.add(tabs, BorderLayout.WEST);
        roleBtn = new FButton("Đổi quyền", Icons.SHIELDUSER, FButton.Kind.SOFT, new Runnable() { public void run() { changeRole(); } });
        delBtn = new FButton("Xóa", Icons.TRASH, FButton.Kind.DANGER, new Runnable() { public void run() { deleteUser(); } });
        cleanupBtn = new FButton("Dọn log ngay", Icons.TRASH, FButton.Kind.SOFT, new Runnable() { public void run() { cleanupLogs(); } });
        cleanupBtn.setVisible(false);
        refreshBtn = new FButton("Làm mới", Icons.SEARCH, FButton.Kind.GHOST, new Runnable() { public void run() { load(); } });
        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        right.setOpaque(false);
        right.add(roleBtn); right.add(delBtn); right.add(cleanupBtn); right.add(refreshBtn);
        bar.add(right, BorderLayout.EAST);

        Card tableCard = new Card(2, 16f, true);
        tableCard.setLayout(new BorderLayout());
        tableHost.setOpaque(false);
        tableHost.add(users.scroll(), "0");
        tableHost.add(reqLogs.scroll(), "1");
        tableHost.add(errLogs.scroll(), "2");
        tableCard.add(tableHost, BorderLayout.CENTER);

        JPanel mid = new JPanel(new BorderLayout(0, 14));
        mid.setOpaque(false);
        mid.add(bar, BorderLayout.NORTH);
        mid.add(tableCard, BorderLayout.CENTER);
        center.add(stats, BorderLayout.NORTH);
        center.add(mid, BorderLayout.CENTER);
        add(center, BorderLayout.CENTER);

        tabs.setListener(new SegTabs.Listener() {
            public void changed(int i) {
                cards.show(tableHost, String.valueOf(i));
                roleBtn.setVisible(i == 0);
                delBtn.setVisible(i == 0);
                cleanupBtn.setVisible(i == 1);
            }
        });
        load();
    }

    private void load() {
        refreshBtn.setLoading(true);
        Async.run(new java.util.concurrent.Callable<Object[]>() {
            public Object[] call() throws Exception {
                Backend b = Session.backend;
                return new Object[]{b.adminUsers(), b.requestLogs(500), b.errorLogs(500)};
            }
        }, new Async.Ok<Object[]>() {
            @SuppressWarnings("unchecked") public void accept(Object[] d) {
                refreshBtn.setLoading(false);
                userData = (List<AdminUser>) d[0];
                List<ReqLog> rl = (List<ReqLog>) d[1];
                List<ErrLog> el = (List<ErrLog>) d[2];
                List<Object[]> r = new ArrayList<Object[]>();
                for (AdminUser u : userData) r.add(new Object[]{u.id, u.username, u.email, u.role});
                users.setRows(r);
                r = new ArrayList<Object[]>();
                for (ReqLog l : rl) r.add(new Object[]{FMT.format(new Date(l.at)), l.method, l.url, l.username == null ? "" : l.username, l.ip, String.valueOf(l.status), l.ms});
                reqLogs.setRows(r);
                r = new ArrayList<Object[]>();
                for (ErrLog l : el) r.add(new Object[]{FMT.format(new Date(l.at)), String.valueOf(l.status), l.type, l.message, l.path, l.user == null ? "" : l.user});
                errLogs.setRows(r);
                sUsers.set(userData.size());
                sReq.set(rl.size());
                sErr.set(el.size());
            }
        }, new Async.Fail() {
            public void accept(Exception e) { refreshBtn.setLoading(false); nav.overlay().toast(e.getMessage(), true); }
        });
    }

    private AdminUser selected() {
        int r = users.getSelectedRow();
        if (r < 0 || r >= userData.size()) { nav.overlay().toast("Hãy chọn một người dùng trong bảng", true); return null; }
        return userData.get(users.convertRowIndexToModel(r));
    }

    private void changeRole() {
        final AdminUser u = selected();
        if (u == null) return;
        if (u.username.equals(Session.me())) { nav.overlay().toast("Không thể đổi quyền của chính bạn", true); return; }
        final String next = "ADMIN".equalsIgnoreCase(u.role) ? "USER" : "ADMIN";
        Dialogs.confirm(nav.overlay(), "Đổi quyền", "Đổi quyền của " + u.username + " thành " + next + "?", "Đổi quyền", false, new Runnable() {
            public void run() {
                Async.run(new java.util.concurrent.Callable<Boolean>() {
                              public Boolean call() throws Exception { Session.backend.adminSetRole(u.id, next); return true; }
                          }, new Async.Ok<Boolean>() {
                              public void accept(Boolean b) {
                                  String msg = "ADMIN".equalsIgnoreCase(next)
                                          ? "Người này cần đăng nhập lại để thấy giao diện admin"
                                          : "Đã cập nhật quyền";
                                  nav.overlay().toast(msg, false);
                                  load();
                              }
                          },
                        new Async.Fail() { public void accept(Exception e) { nav.overlay().toast(e.getMessage(), true); } });
            }
        });
    }

    private void deleteUser() {
        final AdminUser u = selected();
        if (u == null) return;
        if (u.username.equals(Session.me())) { nav.overlay().toast("Không thể xóa chính bạn", true); return; }
        Dialogs.confirm(nav.overlay(), "Xóa người dùng", "Xóa tài khoản " + u.username + "? Hành động này không thể hoàn tác.", "Xóa", true, new Runnable() {
            public void run() {
                Async.run(new java.util.concurrent.Callable<Boolean>() {
                              public Boolean call() throws Exception { Session.backend.adminDeleteUser(u.id); return true; }
                          }, new Async.Ok<Boolean>() { public void accept(Boolean b) { nav.overlay().toast("Đã xóa " + u.username, false); load(); } },
                        new Async.Fail() { public void accept(Exception e) { nav.overlay().toast(e.getMessage(), true); } });
            }
        });
    }

    private void cleanupLogs() {
        String input = JOptionPane.showInputDialog(this, "Xóa các request log cũ hơn bao nhiêu ngày?", "30");
        if (input == null) return;
        final int days;
        try {
            days = Integer.parseInt(input.trim());
            if (days < 1) throw new NumberFormatException();
        } catch (NumberFormatException ex) {
            nav.overlay().toast("Vui lòng nhập số ngày hợp lệ (>= 1)", true);
            return;
        }
        Dialogs.confirm(nav.overlay(), "Dọn nhật ký request",
                "Xóa tất cả bản ghi request_logs cũ hơn " + days + " ngày?",
                "Dọn ngay", true, new Runnable() {
                    public void run() {
                        cleanupBtn.setLoading(true);
                        Async.run(new java.util.concurrent.Callable<Integer>() {
                            public Integer call() throws Exception {
                                return Session.backend.cleanupRequestLogs(days);
                            }
                        }, new Async.Ok<Integer>() {
                            public void accept(Integer deleted) {
                                cleanupBtn.setLoading(false);
                                nav.overlay().toast("Đã xóa " + deleted + " bản ghi log cũ hơn " + days + " ngày", false);
                                load();
                            }
                        }, new Async.Fail() {
                            public void accept(Exception e) {
                                cleanupBtn.setLoading(false);
                                nav.overlay().toast(e.getMessage(), true);
                            }
                        });
                    }
                });
    }

    /**
     * Thẻ thống kê có số đếm chạy lên.
     * Vẽ trực tiếp bằng Graphics2D sắc nét, dùng AlphaComposite.Src để làm sạch lòng thẻ,
     * tránh hiện tượng bóng ma và lem viền khi số liệu chạy hiệu ứng.
     */
    private static final class Stat extends JComponent {
        private final String label; private final Icons icon;
        private float shown; private int target;
        private Anim.Tween anim;
        private static final java.text.NumberFormat NUM_FMT = java.text.NumberFormat.getIntegerInstance();

        Stat(String label, Icons icon) {
            this.label = label;
            this.icon = icon;
            setOpaque(false);
        }

        void set(int n) {
            if (anim != null) anim.cancel();
            final float from = shown; target = n;
            anim = Anim.run(700, new Anim.Update() {
                public void apply(float t) {
                    shown = from + (target - from) * Anim.easeOut(t);
                    repaint();
                }
            });
        }

        @Override protected void paintComponent(Graphics g0) {
            int w = getWidth(), fullH = getHeight();
            if (w <= 0 || fullH <= 6) return;
            Graphics2D g = Gfx.g2(g0);
            int h = fullH - 6;

            // Nền thẻ bo góc
            g.setColor(Theme.surface());
            g.fill(Gfx.rr(0, 0, w, h, 16));

            // Viền nhẹ
            g.setColor(Theme.border());
            g.draw(Gfx.rr(0.5f, 0.5f, w - 1, h - 1, 16));

            // Nền icon và icon
            g.setColor(Theme.accentSoft());
            g.fill(Gfx.rr(18, (h - 48) / 2f, 48, 48, 14));
            icon.paint(g, 30, (h - 24) / 2f, 24, Theme.accent());

            // Nhãn tiêu đề
            g.setFont(Theme.font(Font.PLAIN, 13f));
            g.setColor(Theme.muted());
            g.drawString(label, 82, h / 2 - 8);

            // Con số thống kê
            g.setFont(Theme.font(Font.BOLD, 28f));
            g.setColor(Theme.text());
            String numStr = NUM_FMT.format(Math.round(shown));
            g.drawString(numStr, 82, h / 2 + 26);

            g.dispose();
        }
    }
}