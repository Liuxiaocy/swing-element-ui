package org.swelement.ui;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.swelement.core.Animator;
import org.swelement.core.ElementTheme;
import org.swelement.core.theme.Theme;
import org.swelement.core.theme.ThemeManager;

import javax.swing.JComponent;
import javax.swing.JList;
import javax.swing.text.JTextComponent;
import java.awt.Color;
import java.awt.Component;
import java.awt.Composite;
import java.awt.Container;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsConfiguration;
import java.awt.Image;
import java.awt.Paint;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.Stroke;
import java.awt.font.FontRenderContext;
import java.awt.font.GlyphVector;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.awt.image.BufferedImageOp;
import java.awt.image.ImageObserver;
import java.awt.image.RenderedImage;
import java.awt.image.renderable.RenderableImage;
import java.text.AttributedCharacterIterator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * 禁用态统一收口与 loading 拆分契约（批次二 · 6）：
 * <ol>
 *   <li>各组件包私有禁用墨助手在明暗两主题下均精确返回 {@code theme().getTextDisabled()}；</li>
 *   <li>9 个包裹原始 Swing {@link JTextComponent} 的组件在构造及主题热切后均同步
 *       {@code disabledTextColor} 为当前主题的 {@code getTextDisabled()}；</li>
 *   <li>通过 {@link ColorRecordingGraphics2D} 在绘制期直接捕获实际传入 {@code drawString} /
 *       {@code fill} / {@code draw} 的精确 {@link Color}，彻底脱离字体栅格与抗锯齿像素容差
 *       （跨 Windows / Ubuntu Linux / macOS 与 JDK 8/11/17/21/26 确定性通过，且杜绝暗色假绿）。</li>
 * </ol>
 */
public class DisabledStateContractTest {

    private String savedTheme;
    private boolean savedAnim;

    @Before
    public void setUp() {
        ThemeManager.ensureDefaultTheme();
        savedTheme = ThemeManager.getCurrent().getName();
        savedAnim = Animator.isAnimationsEnabled();
        Animator.setAnimationsEnabled(false);
    }

    @After
    public void tearDown() {
        try {
            ThemeManager.setCurrent(savedTheme);
        } finally {
            Animator.setAnimationsEnabled(savedAnim);
        }
    }

    @Test
    public void disabledInkHelpersAlwaysReturnThemeTokenInBothThemes() {
        AstCascader.Option opt = new AstCascader.Option("节点");
        AstCascader cascader = new AstCascader(Collections.singletonList(opt), 1);
        AstSelect select = new AstSelect(new String[]{"A", "B"});
        AstMenu menu = new AstMenu();
        AstContextMenu contextMenu = new AstContextMenu();
        AstDropdown dropdown = new AstDropdown("菜单", new AstDropdown.Item[]{ new AstDropdown.Item("项", null) });
        AstPagination pagination = new AstPagination(50, 10, 1);
        AstTree tree = new AstTree(new AstTree.TreeNode("根"));

        for (String tn : new String[]{"element-light", "element-dark"}) {
            ThemeManager.setCurrent(tn);
            Color want = ThemeManager.getCurrent().getTextDisabled();
            assertEquals(tn + " AstCascader.disabledInk", want, cascader.disabledInk());
            assertEquals(tn + " AstSelect.disabledInk", want, select.disabledInk());
            assertEquals(tn + " AstMenu.disabledInk", want, menu.disabledInk());
            assertEquals(tn + " AstContextMenu.disabledInk()", want, contextMenu.disabledInk());
            assertEquals(tn + " AstContextMenu.disabledInk(true)", want, contextMenu.disabledInk(true));
            assertEquals(tn + " AstDropdown.disabledInk", want, dropdown.disabledInk());
            assertEquals(tn + " AstPagination.disabledInk", want, pagination.disabledInk());
            assertEquals(tn + " AstTree.rowDisabledInk", want, tree.rowDisabledInk());
            assertEquals(tn + " AstTimePicker.TimePanel.disabledItemInk",
                    want, AstTimePicker.TimePanel.disabledItemInk());
        }
    }

    @Test
    public void embeddedTextComponentsSyncDisabledTextColorAcrossThemes() {
        ThemeManager.setCurrent("element-light");
        AstInput input = new AstInput("占位");
        AstTextArea textArea = new AstTextArea("占位", 2, 12);
        AstInputNumber inputNumber = new AstInputNumber(0, 100, 1, 10);
        AstFloatField floatField = new AstFloatField("标签");
        AstSelect filterableSelect = new AstSelect(false, true);
        AstMentions mentions = new AstMentions();
        AstPagination pagination = new AstPagination(50, 10, 1);
        AstTransfer transfer = new AstTransfer(Collections.singletonList(new AstTransfer.Item("1", "项1")));
        AstMarkdown markdown = new AstMarkdown();

        JComponent[] hosts = {
                input, textArea, inputNumber, floatField, filterableSelect,
                mentions, pagination, transfer, markdown
        };
        String[] names = {
                "AstInput", "AstTextArea", "AstInputNumber", "AstFloatField", "AstSelect",
                "AstMentions", "AstPagination", "AstTransfer", "AstMarkdown"
        };

        for (String tn : new String[]{"element-light", "element-dark", "element-light"}) {
            ThemeManager.setCurrent(tn);
            Color want = ThemeManager.getCurrent().getTextDisabled();
            for (int i = 0; i < hosts.length; i++) {
                List<JTextComponent> fields = collectTextComponents(hosts[i]);
                assertFalse(names[i] + " 应至少包含一个内嵌 JTextComponent", fields.isEmpty());
                for (JTextComponent tc : fields) {
                    assertEquals(tn + " " + names[i] + " disabledTextColor 应等于 getTextDisabled()",
                            want, tc.getDisabledTextColor());
                }
            }
        }
    }

    @Test
    public void buttonDisabledUsesTokenWhileLinkAndTextLoadingPreserveAA() {
        for (String tn : new String[]{"element-light", "element-dark"}) {
            ThemeManager.setCurrent(tn);
            Theme t = ThemeManager.getCurrent();
            Color dis = t.getTextDisabled();

            // 1. default disabled -> exact textDisabled
            AstButton defDis = new AstButton("BtnDef");
            defDis.setEnabled(false);
            assertEquals(tn + " AstButton default disabled", dis,
                    recordPaint(defDis, 120, 34).colorOfText("BtnDef"));

            // 2. plain disabled -> exact textDisabled
            AstButton plainDis = new AstButton("BtnPlain", AstButton.PRIMARY, true);
            plainDis.setEnabled(false);
            assertEquals(tn + " AstButton plain disabled", dis,
                    recordPaint(plainDis, 120, 34).colorOfText("BtnPlain"));

            // 3. textStyle disabled -> exact textDisabled
            AstButton textDis = new AstButton("BtnText");
            textDis.setTextStyle(true);
            textDis.setEnabled(false);
            assertEquals(tn + " AstButton textStyle disabled", dis,
                    recordPaint(textDis, 120, 34).colorOfText("BtnText"));

            // 4. link disabled -> exact textDisabled
            AstButton linkDis = new AstButton("BtnLink", AstButton.PRIMARY, false);
            linkDis.setLinkStyle(true);
            linkDis.setEnabled(false);
            assertEquals(tn + " AstButton link disabled", dis,
                    recordPaint(linkDis, 120, 34).colorOfText("BtnLink"));

            // 5. link loading -> 精确匹配 PRIMARY linkFg（>= 4.5:1，且绝不等于 textDisabled 或 textRegular）
            AstButton linkLoad = new AstButton("BtnLink", AstButton.PRIMARY, false);
            linkLoad.setLinkStyle(true);
            linkLoad.setLoadingText("LoadLink");
            linkLoad.setLoading(true);
            Color wantLinkLoad = ElementTheme.ensureContrast(t.getPrimary(), t.getFillBlank(), 4.5f);
            Color gotLinkLoad = recordPaint(linkLoad, 140, 34).colorOfText("LoadLink");
            assertEquals(tn + " AstButton link loading 应精确匹配 linkFg(PRIMARY)", wantLinkLoad, gotLinkLoad);
            assertNotEquals(tn + " AstButton link loading 不得退化为禁用令牌", dis, gotLinkLoad);
            assertTrue(tn + " AstButton link loading >= 4.5:1",
                    ElementTheme.contrastRatio(gotLinkLoad, t.getFillBlank()) >= 4.5f);

            // 6. textStyle loading -> 精确匹配 textStyleFg（>= 4.5:1，且绝不等于 textDisabled）
            AstButton textLoad = new AstButton("BtnText");
            textLoad.setTextStyle(true);
            textLoad.setLoadingText("LoadText");
            textLoad.setLoading(true);
            Color tintRef = t.isDark()
                    ? ElementTheme.composite(t.getPrimaryFillTint(), t.getFillBlank())
                    : t.getPrimaryFillTint();
            Color wantTextLoad = ElementTheme.ensureContrast(t.getPrimary(), tintRef, 4.5f);
            Color gotTextLoad = recordPaint(textLoad, 140, 34).colorOfText("LoadText");
            assertEquals(tn + " AstButton textStyle loading 应精确匹配 textStyleFg", wantTextLoad, gotTextLoad);
            assertNotEquals(tn + " AstButton textStyle loading 不得退化为禁用令牌", dis, gotTextLoad);
            assertTrue(tn + " AstButton textStyle loading >= 4.5:1",
                    ElementTheme.contrastRatio(gotTextLoad, t.getFillBlank()) >= 4.5f);
        }
    }

    @Test
    public void switchSeparatesDisabledTokenFromLoadingAAAndPreservesSpinnerAndInlineContrast() {
        for (String tn : new String[]{"element-light", "element-dark"}) {
            ThemeManager.setCurrent(tn);
            Theme t = ThemeManager.getCurrent();
            Color dis = t.getTextDisabled();
            Color wantLoadInk = ElementTheme.fadeUntilContrast(t.getTextRegular(), t.getFillBlank(), 4.5f);

            // 1. 禁用态旁注 -> exact textDisabled
            AstSwitch disSw = new AstSwitch();
            disSw.setInactiveText("SwDis");
            disSw.setEnabled(false);
            assertEquals(tn + " AstSwitch disabled sideText", dis,
                    recordPaint(disSw, 130, 28).colorOfText("SwDis"));

            // 2. 加载态旁注 -> exact loadingInk (双主题均 != textDisabled 且 >= 4.5:1)
            AstSwitch loadSw = new AstSwitch();
            loadSw.setInactiveText("SwLoad");
            loadSw.setLoading(true);
            PaintLog loadLog = recordPaint(loadSw, 130, 28);
            Color gotLoadText = loadLog.colorOfText("SwLoad");
            assertEquals(tn + " AstSwitch loading sideText 应精确匹配 loadingInk", wantLoadInk, gotLoadText);
            assertNotEquals(tn + " AstSwitch loading sideText 不得退化为 textDisabled", dis, gotLoadText);
            assertTrue(tn + " AstSwitch loading sideText >= 4.5:1",
                    ElementTheme.contrastRatio(gotLoadText, t.getFillBlank()) >= 4.5f);

            // 3. 加载旋转图标画在变暗白滑块上：图标色对实际滑块色 >= 4.5:1（含 !isEnabled && loading）
            for (boolean alsoDisabled : new boolean[]{false, true}) {
                AstSwitch spSw = new AstSwitch();
                spSw.setLoading(true);
                if (alsoDisabled) spSw.setEnabled(false);
                PaintLog spLog = recordPaint(spSw, 60, 28);
                Color knobColor = spLog.lastOvalFillColor();
                Color spinColor = spLog.lastDrawColor();
                assertNotNull(tn + " AstSwitch 应绘出滑块", knobColor);
                assertNotNull(tn + " AstSwitch 加载态应绘出旋转标记", spinColor);
                float r = ElementTheme.contrastRatio(spinColor, knobColor);
                assertTrue(tn + " (dis=" + alsoDisabled + ") AstSwitch 加载图标对滑块应 >= 4.5:1, got " + r
                        + " spin=" + hex(spinColor) + " knob=" + hex(knobColor), r >= 4.5f);
            }

            // 4. inlinePrompt 在禁用与加载态下保持白墨，对淡出轨道 >= 3.0:1
            for (boolean isLoad : new boolean[]{false, true}) {
                AstSwitch inSw = new AstSwitch();
                inSw.setInlinePrompt(true);
                inSw.setInactiveText("OFF");
                if (isLoad) inSw.setLoading(true); else inSw.setEnabled(false);
                PaintLog inLog = recordPaint(inSw, 60, 28);
                Color trackColor = inLog.firstFillColor();
                Color inlineColor = inLog.colorOfText("OFF");
                assertEquals(tn + " inlinePrompt (load=" + isLoad + ") 应保持白墨", Color.WHITE, inlineColor);
                float r = ElementTheme.contrastRatio(inlineColor, trackColor);
                assertTrue(tn + " inlinePrompt (load=" + isLoad + ") 对轨道应 >= 3.0:1, got " + r, r >= 3.0f);
            }
        }
    }

    @Test
    public void disabledTriggersControlsSegmentedSelectedAndTimePanelPaintTokenInk() {
        for (String tn : new String[]{"element-light", "element-dark"}) {
            ThemeManager.setCurrent(tn);
            Theme t = ThemeManager.getCurrent();
            Color dis = t.getTextDisabled();
            Color blank = t.getFillBlank();

            // AstColorPicker disabled trigger
            AstColorPicker cp = new AstColorPicker();
            cp.setColor(new Color(0x409EFF));
            cp.setEnabled(false);
            assertEquals(tn + " AstColorPicker disabled", dis,
                    recordPaint(cp, 140, 32).colorOfText("#409EFF"));

            // AstTimePicker disabled trigger
            AstTimePicker tp = new AstTimePicker();
            tp.setTime(9, 30, 0);
            tp.setEnabled(false);
            assertEquals(tn + " AstTimePicker disabled", dis,
                    recordPaint(tp, 140, 32).colorOfText("09:30:00"));

            // AstTimePicker.TimePanel disabled cell renderer：必须保持 enabled=true 以便画出 textDisabled
            AstTimePicker.TimePanel panel = new AstTimePicker.TimePanel(
                    false, 12, 0, 0,
                    new AstTimePicker.TimePanel.Callback() {
                        @Override public void onPick(int h, int m, int s) { }
                        @Override public void onConfirm() { }
                    },
                    true,
                    new Supplier<int[]>() {
                        @Override public int[] get() { return new int[]{10, 0, 0}; }
                    },
                    false);
            @SuppressWarnings("unchecked")
            JList<String> hourList = (JList<String>) findFirstList(panel);
            assertNotNull(tn + " TimePanel 应包含小时列 JList", hourList);
            Component cell = hourList.getCellRenderer().getListCellRendererComponent(
                    hourList, "05", 5, false, false);
            assertTrue(tn + " TimePanel 禁用行渲染器应保持 enabled=true（否则 LAF 忽略 foreground）",
                    cell.isEnabled());
            assertEquals(tn + " TimePanel 禁用行前景应等于 textDisabled", dis, cell.getForeground());
            assertEquals(tn + " TimePanel 禁用行底色应等于 fillBlank", blank, cell.getBackground());
            assertEquals(tn + " TimePanel 禁用行实际绘制文字色应等于 textDisabled", dis,
                    recordPaint((JComponent) cell, 56, 26).colorOfText("05"));

            // AstSelect single display disabled
            AstSelect sel = new AstSelect(new String[]{"OptOne"});
            sel.setSelectedIndex(0);
            sel.setEnabled(false);
            assertEquals(tn + " AstSelect display disabled", dis,
                    recordPaint(sel, 140, 32).colorOfText("OptOne"));

            // AstCascader trigger disabled
            AstCascader.Option opt = new AstCascader.Option("East");
            AstCascader cas = new AstCascader(Collections.singletonList(opt), 1);
            cas.setSelectedPath(Collections.singletonList("East"));
            cas.setEnabled(false);
            assertEquals(tn + " AstCascader trigger disabled", dis,
                    recordPaint(cas, 140, 32).colorOfText("East"));

            // AstTreeSelect trigger disabled
            AstTreeSelect.Node root = new AstTreeSelect.Node("Corp");
            AstTreeSelect.Node leaf = new AstTreeSelect.Node("Dev");
            root.addChild(leaf);
            AstTreeSelect ts = new AstTreeSelect(root);
            ts.setSelected(leaf);
            ts.setEnabled(false);
            assertEquals(tn + " AstTreeSelect trigger disabled", dis,
                    recordPaint(ts, 140, 32).colorOfText("Corp/Dev"));

            // AstRadio disabled
            AstRadio radio = new AstRadio("RadDis");
            radio.setEnabled(false);
            assertEquals(tn + " AstRadio disabled", dis,
                    recordPaint(radio, 120, 28).colorOfText("RadDis"));

            // AstSegmented disabled（同时覆盖已选段 SegA 与未选段 SegB，及已选段禁用底 >= 3.0:1）
            AstSegmented seg = new AstSegmented();
            seg.addItem("SegA").addItem("SegB");
            seg.setSelectedIndex(0);
            seg.setEnabled(false);
            PaintLog segLog = recordPaint(seg, 160, 32);
            assertEquals(tn + " AstSegmented selected-disabled text", dis, segLog.colorOfText("SegA"));
            assertEquals(tn + " AstSegmented unselected-disabled text", dis, segLog.colorOfText("SegB"));
            assertTrue(tn + " AstSegmented 禁用态应先画轨道底再画选中段底", segLog.fills.size() >= 2);
            Color segSelBg = segLog.fills.get(1);
            float segSelRatio = ElementTheme.contrastRatio(dis, segSelBg);
            assertTrue(tn + " AstSegmented 已选+禁用文字对选中底应 >= 3.0:1, got " + segSelRatio
                    + " bg=" + hex(segSelBg), segSelRatio >= 3.0f);

            // AstSplitButton disabled
            AstSplitButton sb = new AstSplitButton("SaveBtn");
            sb.setEnabled(false);
            assertEquals(tn + " AstSplitButton disabled", dis,
                    recordPaint(sb, 130, 32).colorOfText("SaveBtn"));

            // AstCloseButton disabled
            AstCloseButton cb = new AstCloseButton(20);
            cb.setEnabled(false);
            cb.setAlpha(1f);
            Color cbDraw = recordPaint(cb, 20, 20).lastDrawColor();
            assertEquals(tn + " AstCloseButton disabled", dis, cbDraw);

            // AstRate disabled（实心星填充应命中 textDisabled）
            AstRate rate = new AstRate();
            rate.setValue(3f);
            rate.setEnabled(false);
            assertTrue(tn + " AstRate disabled 应以 textDisabled 填充星形",
                    recordPaint(rate, 160, 30).fills.contains(dis));

            // AstFloatField：启用态浮动标签匹配 dimmedTextColor（!= textDisabled 且 >= 4.5:1）；禁用态匹配 textDisabled
            AstFloatField ffEn = new AstFloatField("FloatLbl");
            Color expectedFloatLabel = ElementTheme.lerp(
                    ElementTheme.composite(t.getTextPrimary(), blank), blank, 0.30f);
            Color gotEnLabel = recordPaint(ffEn, 180, 44).colorOfText("FloatLbl");
            assertEquals(tn + " AstFloatField enabled label 应匹配 dimmedTextColor", expectedFloatLabel, gotEnLabel);
            assertNotEquals(tn + " AstFloatField enabled label 不得等于 textDisabled", dis, gotEnLabel);
            assertTrue(tn + " AstFloatField enabled label >= 4.5:1",
                    ElementTheme.contrastRatio(gotEnLabel, blank) >= 4.5f);

            AstFloatField ffDis = new AstFloatField("FloatLbl");
            ffDis.setEnabled(false);
            assertEquals(tn + " AstFloatField disabled label", dis,
                    recordPaint(ffDis, 180, 44).colorOfText("FloatLbl"));
        }
    }

    private static JList<?> findFirstList(Container c) {
        for (Component ch : c.getComponents()) {
            if (ch instanceof JList<?>) return (JList<?>) ch;
            if (ch instanceof Container) {
                JList<?> found = findFirstList((Container) ch);
                if (found != null) return found;
            }
        }
        return null;
    }

    private static List<JTextComponent> collectTextComponents(Container root) {
        List<JTextComponent> out = new ArrayList<JTextComponent>();
        walk(root, out);
        return out;
    }

    private static void walk(Container c, List<JTextComponent> out) {
        for (Component ch : c.getComponents()) {
            if (ch instanceof JTextComponent) out.add((JTextComponent) ch);
            if (ch instanceof Container) walk((Container) ch, out);
        }
    }

    private static void layoutTree(Container c) {
        c.doLayout();
        for (Component ch : c.getComponents()) {
            if (ch instanceof Container) layoutTree((Container) ch);
        }
    }

    private static PaintLog recordPaint(JComponent c, int w, int h) {
        c.setSize(w, h);
        layoutTree(c);
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D raw = img.createGraphics();
        PaintLog log = new PaintLog();
        ColorRecordingGraphics2D rec = new ColorRecordingGraphics2D(raw, log);
        try {
            c.paint(rec);
        } finally {
            rec.dispose();
        }
        return log;
    }

    private static String hex(Color c) {
        return String.format("#%02X%02X%02X", c.getRed(), c.getGreen(), c.getBlue());
    }

    /** 记录绘制期精确传给 Graphics2D 的文本、填充与描边颜色（脱离字体栅格）。 */
    private static final class PaintLog {
        final List<String> texts = new ArrayList<String>();
        final List<Color> textColors = new ArrayList<Color>();
        final List<Color> fills = new ArrayList<Color>();
        final List<Color> ovalFills = new ArrayList<Color>();
        final List<Color> draws = new ArrayList<Color>();

        Color colorOfText(String expected) {
            for (int i = texts.size() - 1; i >= 0; i--) {
                String s = texts.get(i);
                if (expected.equals(s) || (s != null && s.contains(expected))) {
                    return textColors.get(i);
                }
            }
            throw new AssertionError("未捕获到文本 [" + expected + "] 的 drawString 调用，实际捕获=" + texts);
        }

        Color firstFillColor() { return fills.isEmpty() ? null : fills.get(0); }
        Color lastOvalFillColor() { return ovalFills.isEmpty() ? null : ovalFills.get(ovalFills.size() - 1); }
        Color lastDrawColor() { return draws.isEmpty() ? null : draws.get(draws.size() - 1); }
    }

    /** 轻量 Graphics2D 代理：递归包装 create()，忠实记录 drawString / fill / draw 时的 Color。 */
    private static final class ColorRecordingGraphics2D extends Graphics2D {
        private final Graphics2D g;
        private final PaintLog log;

        ColorRecordingGraphics2D(Graphics2D g, PaintLog log) {
            this.g = g;
            this.log = log;
        }

        private void recordText(String s) {
            log.texts.add(s);
            log.textColors.add(g.getColor());
        }

        @Override public Graphics create() { return new ColorRecordingGraphics2D((Graphics2D) g.create(), log); }
        @Override public Graphics create(int x, int y, int w, int h) { return new ColorRecordingGraphics2D((Graphics2D) g.create(x, y, w, h), log); }
        @Override public void drawString(String str, int x, int y) { recordText(str); g.drawString(str, x, y); }
        @Override public void drawString(String str, float x, float y) { recordText(str); g.drawString(str, x, y); }
        @Override public void drawString(AttributedCharacterIterator it, int x, int y) { g.drawString(it, x, y); }
        @Override public void drawString(AttributedCharacterIterator it, float x, float y) { g.drawString(it, x, y); }
        @Override public void drawChars(char[] data, int off, int len, int x, int y) { recordText(new String(data, off, len)); g.drawChars(data, off, len, x, y); }
        @Override public void draw(Shape s) { log.draws.add(g.getColor()); g.draw(s); }
        @Override public void drawLine(int x1, int y1, int x2, int y2) { log.draws.add(g.getColor()); g.drawLine(x1, y1, x2, y2); }
        @Override public void drawRect(int x, int y, int w, int h) { log.draws.add(g.getColor()); g.drawRect(x, y, w, h); }
        @Override public void drawRoundRect(int x, int y, int w, int h, int aw, int ah) { log.draws.add(g.getColor()); g.drawRoundRect(x, y, w, h, aw, ah); }
        @Override public void drawOval(int x, int y, int w, int h) { log.draws.add(g.getColor()); g.drawOval(x, y, w, h); }
        @Override public void drawArc(int x, int y, int w, int h, int sa, int aa) { log.draws.add(g.getColor()); g.drawArc(x, y, w, h, sa, aa); }
        @Override public void drawPolyline(int[] xp, int[] yp, int n) { log.draws.add(g.getColor()); g.drawPolyline(xp, yp, n); }
        @Override public void drawPolygon(int[] xp, int[] yp, int n) { log.draws.add(g.getColor()); g.drawPolygon(xp, yp, n); }
        @Override public void fill(Shape s) {
            log.fills.add(g.getColor());
            if (s instanceof Ellipse2D) log.ovalFills.add(g.getColor());
            g.fill(s);
        }
        @Override public void fillRect(int x, int y, int w, int h) { log.fills.add(g.getColor()); g.fillRect(x, y, w, h); }
        @Override public void fillRoundRect(int x, int y, int w, int h, int aw, int ah) { log.fills.add(g.getColor()); g.fillRoundRect(x, y, w, h, aw, ah); }
        @Override public void fillOval(int x, int y, int w, int h) { log.fills.add(g.getColor()); log.ovalFills.add(g.getColor()); g.fillOval(x, y, w, h); }
        @Override public void fillArc(int x, int y, int w, int h, int sa, int aa) { log.fills.add(g.getColor()); g.fillArc(x, y, w, h, sa, aa); }
        @Override public void fillPolygon(int[] xp, int[] yp, int n) { log.fills.add(g.getColor()); g.fillPolygon(xp, yp, n); }
        @Override public boolean drawImage(Image img, AffineTransform xform, ImageObserver obs) { return g.drawImage(img, xform, obs); }
        @Override public void drawImage(BufferedImage img, BufferedImageOp op, int x, int y) { g.drawImage(img, op, x, y); }
        @Override public void drawRenderedImage(RenderedImage img, AffineTransform xform) { g.drawRenderedImage(img, xform); }
        @Override public void drawRenderableImage(RenderableImage img, AffineTransform xform) { g.drawRenderableImage(img, xform); }
        @Override public void drawGlyphVector(GlyphVector gv, float x, float y) { g.drawGlyphVector(gv, x, y); }
        @Override public boolean hit(Rectangle rect, Shape s, boolean onStroke) { return g.hit(rect, s, onStroke); }
        @Override public GraphicsConfiguration getDeviceConfiguration() { return g.getDeviceConfiguration(); }
        @Override public void setComposite(Composite comp) { g.setComposite(comp); }
        @Override public void setPaint(Paint paint) { g.setPaint(paint); }
        @Override public void setStroke(Stroke s) { g.setStroke(s); }
        @Override public void setRenderingHint(RenderingHints.Key k, Object v) { g.setRenderingHint(k, v); }
        @Override public Object getRenderingHint(RenderingHints.Key k) { return g.getRenderingHint(k); }
        @Override public void setRenderingHints(Map<?, ?> hints) { g.setRenderingHints(hints); }
        @Override public void addRenderingHints(Map<?, ?> hints) { g.addRenderingHints(hints); }
        @Override public RenderingHints getRenderingHints() { return g.getRenderingHints(); }
        @Override public void translate(int x, int y) { g.translate(x, y); }
        @Override public void translate(double tx, double ty) { g.translate(tx, ty); }
        @Override public void rotate(double theta) { g.rotate(theta); }
        @Override public void rotate(double theta, double x, double y) { g.rotate(theta, x, y); }
        @Override public void scale(double sx, double sy) { g.scale(sx, sy); }
        @Override public void shear(double shx, double shy) { g.shear(shx, shy); }
        @Override public void transform(AffineTransform Tx) { g.transform(Tx); }
        @Override public void setTransform(AffineTransform Tx) { g.setTransform(Tx); }
        @Override public AffineTransform getTransform() { return g.getTransform(); }
        @Override public Paint getPaint() { return g.getPaint(); }
        @Override public Composite getComposite() { return g.getComposite(); }
        @Override public void setBackground(Color color) { g.setBackground(color); }
        @Override public Color getBackground() { return g.getBackground(); }
        @Override public Stroke getStroke() { return g.getStroke(); }
        @Override public void clip(Shape s) { g.clip(s); }
        @Override public FontRenderContext getFontRenderContext() { return g.getFontRenderContext(); }
        @Override public Color getColor() { return g.getColor(); }
        @Override public void setColor(Color c) { g.setColor(c); }
        @Override public void setPaintMode() { g.setPaintMode(); }
        @Override public void setXORMode(Color c1) { g.setXORMode(c1); }
        @Override public Font getFont() { return g.getFont(); }
        @Override public void setFont(Font font) { g.setFont(font); }
        @Override public FontMetrics getFontMetrics(Font f) { return g.getFontMetrics(f); }
        @Override public Rectangle getClipBounds() { return g.getClipBounds(); }
        @Override public void clipRect(int x, int y, int w, int h) { g.clipRect(x, y, w, h); }
        @Override public void setClip(int x, int y, int w, int h) { g.setClip(x, y, w, h); }
        @Override public Shape getClip() { return g.getClip(); }
        @Override public void setClip(Shape clip) { g.setClip(clip); }
        @Override public void copyArea(int x, int y, int w, int h, int dx, int dy) { g.copyArea(x, y, w, h, dx, dy); }
        @Override public void clearRect(int x, int y, int w, int h) { g.clearRect(x, y, w, h); }
        @Override public boolean drawImage(Image img, int x, int y, ImageObserver obs) { return g.drawImage(img, x, y, obs); }
        @Override public boolean drawImage(Image img, int x, int y, int w, int h, ImageObserver obs) { return g.drawImage(img, x, y, w, h, obs); }
        @Override public boolean drawImage(Image img, int x, int y, Color bg, ImageObserver obs) { return g.drawImage(img, x, y, bg, obs); }
        @Override public boolean drawImage(Image img, int x, int y, int w, int h, Color bg, ImageObserver obs) { return g.drawImage(img, x, y, w, h, bg, obs); }
        @Override public boolean drawImage(Image img, int dx1, int dy1, int dx2, int dy2, int sx1, int sy1, int sx2, int sy2, ImageObserver obs) {
            return g.drawImage(img, dx1, dy1, dx2, dy2, sx1, sy1, sx2, sy2, obs);
        }
        @Override public boolean drawImage(Image img, int dx1, int dy1, int dx2, int dy2, int sx1, int sy1, int sx2, int sy2, Color bg, ImageObserver obs) {
            return g.drawImage(img, dx1, dy1, dx2, dy2, sx1, sy1, sx2, sy2, bg, obs);
        }
        @Override public void dispose() { g.dispose(); }
    }
}
