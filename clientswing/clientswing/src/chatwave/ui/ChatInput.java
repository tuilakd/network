package chatwave.ui;

import java.awt.*;
import java.awt.event.*;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.text.*;

/**
 * Ô nhập tin nhắn một dòng: gõ chữ (có dấu tiếng Việt) và emoji màu trong cùng một ô.
 * Emoji được hiển thị bằng ảnh ngay trong ô (không bị ô vuông), dán/gõ emoji từ bàn phím
 * của Windows cũng tự đổi thành ảnh. getText() trả về chuỗi Unicode thường để gửi đi.
 */
public class ChatInput extends JPanel {
    private static final String EMOJI = "chatwave.emoji";
    private static final int ISIZE = 20;

    private final JTextPane pane;
    private final String placeholder;
    private final Anim.Fader focus = new Anim.Fader(this);
    private final Anim.Fader err = new Anim.Fader(this);
    private int shake;
    private final List<ActionListener> listeners = new ArrayList<ActionListener>();

    public ChatInput(String placeholder) {
        super(new BorderLayout());
        this.placeholder = placeholder;
        setOpaque(false);
        pane = new JTextPane() {
            // Lấp đầy khung nhìn khi chữ ngắn (để bấm chỗ nào trong ô cũng nhận con trỏ),
            // cuộn ngang khi chữ dài hơn ô.
            @Override public boolean getScrollableTracksViewportWidth() {
                Container p = getParent();
                return p == null || p.getWidth() >= getUI().getPreferredSize(this).width;
            }
            @Override public void paintComponent(Graphics g) {
                applyColors();
                super.paintComponent(g);
            }
        };
        pane.setOpaque(false);
        pane.setFont(Theme.font(Font.PLAIN, 14.5f));
        pane.setCursor(Cursor.getPredefinedCursor(Cursor.TEXT_CURSOR));
        ((AbstractDocument) pane.getDocument()).setDocumentFilter(new Filter());

        JScrollPane sp = new JScrollPane(pane, ScrollPaneConstants.VERTICAL_SCROLLBAR_NEVER,
                ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        sp.setBorder(BorderFactory.createEmptyBorder());
        sp.setOpaque(false);
        sp.getViewport().setOpaque(false);
        int lineH = pane.getFontMetrics(pane.getFont()).getHeight();
        pane.setBorder(new EmptyBorder(4, 0, 4, 0));
        sp.setPreferredSize(new Dimension(10, lineH + 8));
        JPanel mid = new JPanel(new GridBagLayout());
        mid.setOpaque(false);
        GridBagConstraints gc = new GridBagConstraints();
        gc.weightx = 1;
        gc.fill = GridBagConstraints.HORIZONTAL;
        gc.anchor = GridBagConstraints.CENTER;
        mid.add(sp, gc);
        add(mid, BorderLayout.CENTER);
        setBorder(new EmptyBorder(0, 12, 0, 12));

        pane.getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "chatwave-send");
        pane.getActionMap().put("chatwave-send", new AbstractAction() {
            public void actionPerformed(ActionEvent e) { fire(); }
        });
        pane.addFocusListener(new FocusAdapter() {
            @Override public void focusGained(FocusEvent e) { focus.to(1f, 220); repaint(); }
            @Override public void focusLost(FocusEvent e) { focus.to(0f, 220); repaint(); }
        });
        pane.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            public void insertUpdate(javax.swing.event.DocumentEvent e) { repaint(); }
            public void removeUpdate(javax.swing.event.DocumentEvent e) { repaint(); }
            public void changedUpdate(javax.swing.event.DocumentEvent e) { repaint(); }
        });
        addMouseListener(new MouseAdapter() {
            @Override public void mousePressed(MouseEvent e) { pane.requestFocusInWindow(); }
        });
    }

    /** Đặt lại màu chữ/con trỏ theo giao diện sáng/tối hiện tại (gọi mỗi lần vẽ nên không bao giờ lệch màu). */
    private void applyColors() {
        Color fg = Theme.text();
        if (!fg.equals(pane.getForeground())) pane.setForeground(fg);
        pane.setCaretColor(Theme.accent());
        pane.setSelectionColor(Theme.alpha(Theme.accent(), 90));
        pane.setSelectedTextColor(fg);
        if (!fg.equals(lastFg)) {
            lastFg = fg;
            SimpleAttributeSet as = new SimpleAttributeSet();
            StyleConstants.setForeground(as, fg);
            StyledDocument sd = pane.getStyledDocument();
            sd.setCharacterAttributes(0, sd.getLength(), as, false);
            StyleConstants.setForeground(pane.getInputAttributes(), fg);
        }
    }

    private Color lastFg;

    /** Thuộc tính chữ với màu đúng theo giao diện hiện tại. */
    private static SimpleAttributeSet textAttrs() {
        SimpleAttributeSet as = new SimpleAttributeSet();
        StyleConstants.setForeground(as, Theme.text());
        return as;
    }

    private void fire() {
        ActionEvent ev = new ActionEvent(this, ActionEvent.ACTION_PERFORMED, "send");
        for (ActionListener l : new ArrayList<ActionListener>(listeners)) l.actionPerformed(ev);
    }

    /* ---------- emoji icon ---------- */
    private final class EmojiIcon implements Icon {
        private final String hex;
        EmojiIcon(String hex) { this.hex = hex; }
        private int asc() { return pane.getFontMetrics(pane.getFont()).getAscent(); }
        public int getIconWidth() { return ISIZE + 3; }
        // Chiều cao khai báo = độ cao chữ, để dòng không cao lên khi có emoji (chữ không bị lệch)
        public int getIconHeight() { return asc(); }
        public void paintIcon(Component c, Graphics g, int x, int y) {
            BufferedImage im = EmojiRegistry.image(hex, ISIZE, new Runnable() {
                public void run() { pane.repaint(); }
            });
            if (im == null) return;
            int baseline = y + getIconHeight();
            int top = Math.round(baseline - asc() * 0.36f - ISIZE / 2f);
            g.drawImage(im, x + 1, top, null);
        }
    }

    /** Biến mọi emoji được chèn (gõ, dán, chọn) thành icon ảnh; bỏ xuống dòng. */
    private final class Filter extends DocumentFilter {
        @Override public void insertString(FilterBypass fb, int off, String s, AttributeSet a) throws BadLocationException {
            replace(fb, off, 0, s, a);
        }

        @Override public void replace(FilterBypass fb, int off, int len, String s, AttributeSet a) throws BadLocationException {
            if (s == null || s.isEmpty()) {
                super.replace(fb, off, len, s, s == null ? a : textAttrs());
                return;
            }
            s = s.replace("\r", "").replace('\n', ' ');
            boolean first = true;
            for (EmojiParser.Segment seg : EmojiParser.parse(s)) {
                int l = first ? len : 0;
                first = false;
                if (seg.emoji && seg.hex != null && EmojiRegistry.hasHex(seg.hex)) {
                    SimpleAttributeSet at = new SimpleAttributeSet();
                    StyleConstants.setIcon(at, new EmojiIcon(seg.hex));
                    at.addAttribute(EMOJI, seg.text);
                    super.replace(fb, off, l, " ", at);
                    off += 1;
                } else {
                    super.replace(fb, off, l, seg.text, textAttrs());
                    off += seg.text.length();
                }
            }
        }
    }

    /* ---------- API giống FField ---------- */
    public String getText() {
        Document d = pane.getDocument();
        StyledDocument sd = (StyledDocument) d;
        StringBuilder sb = new StringBuilder();
        try {
            String raw = d.getText(0, d.getLength());
            for (int i = 0; i < raw.length(); i++) {
                Object em = sd.getCharacterElement(i).getAttributes().getAttribute(EMOJI);
                sb.append(em != null ? em.toString() : String.valueOf(raw.charAt(i)));
            }
        } catch (BadLocationException e) { /* bỏ qua */ }
        return sb.toString();
    }

    public void setText(String s) { pane.setText(""); if (s != null && !s.isEmpty()) pane.replaceSelection(s); }
    public void insertEmoji(String unicode) { pane.replaceSelection(unicode); pane.requestFocusInWindow(); }
    public JTextComponent getInput() { return pane; }
    public void addActionListener(ActionListener l) { listeners.add(l); }
    @Override public void addKeyListener(KeyListener l) { pane.addKeyListener(l); }
    @Override public void requestFocus() { pane.requestFocusInWindow(); }

    public void flagError() {
        err.v = 1f;
        err.to(0f, 1600);
        Anim.run(380, new Anim.Update() {
            public void apply(float t) { shake = (int) (Math.sin(t * Math.PI * 6) * 6 * (1 - t)); repaint(); }
        });
    }

    @Override public Dimension getPreferredSize() { return new Dimension(260, 46); }
    @Override public Dimension getMaximumSize() { return new Dimension(Integer.MAX_VALUE, 46); }

    @Override protected void paintComponent(Graphics g0) {
        applyColors();
        Graphics2D g = Gfx.g2(g0);
        int w = getWidth(), h = getHeight();
        g.translate(shake, 0);
        g.setColor(Theme.surface2());
        g.fill(Gfx.rr(0, 0, w, h, 10));
        g.setColor(Theme.lerp(Theme.border(), Theme.danger(), err.v));
        g.draw(Gfx.rr(0.5f, 0.5f, w - 1, h - 1, 10));
        if (focus.v > 0.01f) {
            float bw = (w - 20) * focus.v;
            g.setColor(Theme.accent());
            g.fill(Gfx.rr((w - bw) / 2f, h - 3, bw, 2.5f, 1.2f));
        }
        if (pane.getDocument().getLength() == 0) {
            g.setFont(Theme.font(Font.PLAIN, 14.5f));
            g.setColor(Theme.muted());
            FontMetrics fm = g.getFontMetrics();
            g.drawString(placeholder, 12f, (h - fm.getHeight()) / 2f + fm.getAscent());
        }
        g.dispose();
    }
}
