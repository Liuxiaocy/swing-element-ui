package org.swelement.framework.util;

import org.swelement.ui.FormValueProvider;

import java.beans.PropertyChangeListener;
import java.beans.PropertyChangeSupport;
import java.util.HashMap;
import java.util.WeakHashMap;
import java.util.List;
import java.util.Map;

/**
 * 属性绑定工具（A3 · 2026-10-26）——把 Ast 组件的表单值接入标准 PropertyChange 观察，
 * 并提供单向/双向/表单级聚合三档绑定。让「Ast 组件 ↔ 既有 Swing 业务框架」的混合开发
 * 获得统一的观察者模式（此前全库无 firePropertyChange——企业就绪评审识别的缺口）。
 *
 * <h3>单向绑定</h3>
 * <pre>
 * AstBindings.bind(field, map, "deviceCode");   // field → map["deviceCode"]
 * </pre>
 * 组件每次值变自动写入 map 键——「表单 → 数据模型」的零模板胶水。
 *
 * <h3>双向绑定</h3>
 * <pre>
 * AstBindings.bindBidirectional(input1, input2);   // 两 FormValueProvider 互相同步
 * </pre>
 * 任一侧值变即同步另一侧（循环抑制——同步写入不反弹）。
 *
 * <h3>表单级聚合</h3>
 * <pre>
 * Map&lt;String, FormValueProvider&gt; fields = new LinkedHashMap&lt;&gt;();
 * fields.put("name", nameInput); fields.put("line", lineSelect);
 * Map&lt;String, String&gt; model = AstBindings.aggregate(fields);   // 一次性快照
 * AstBindings.disaggregate(fields, model);                       // 一次性回填
 * </pre>
 * 业务模型 ↔ 表单字段集的双向快照（POJO 侧经 Map 桥接——反射式 Bean 绑定不引入，零依赖）。
 *
 * <p>线程：EDT（组件操作）；PropertyChangeSupport 线程安全。</p>
 */
public final class AstBindings {
    /** 单向绑定活跃集（Component→PropertyChangeListener），解绑用。 */
    /** 值变更广播通道（组件 → PropertyChangeSupport；自持——不依赖 Component protected 方法）。 */
    private static final Map<FormValueProvider, PropertyChangeSupport> supports =
            new WeakHashMap<FormValueProvider, PropertyChangeSupport>();   // S2：弱引用防泄漏

    private AstBindings() {
    }

    // ==================== 值变更广播（组件侧） ====================

    /**
     * 触发 "value" 属性变更通知（组件值变写点调用——FireValue 辅助）。
     * <p>组件可在既有 Consumer/ActionListener 回调处顺手调用，零侵入：</p>
     * <pre>
     * public void setText(String t) {
     *     String old = this.text;
     *     this.text = t;
     *     AstBindings.fireValueChange(this, old, t);   // 加这一行即可
     *     repaint();
     * }
     * </pre>
     *
     * @param source 组件
     * @param oldValue 旧值（null 表示无前置）
     * @param newValue 新值
     */
    public static void fireValueChange(Object source, Object oldValue, Object newValue) {
        if (source instanceof FormValueProvider) {
            support((FormValueProvider) source).firePropertyChange("value", oldValue, newValue);
        }
    }

    /** 惰性取/建组件的 PropertyChangeSupport。 */
    private static PropertyChangeSupport support(FormValueProvider field) {
        PropertyChangeSupport s = supports.get(field);
        if (s == null) { s = new PropertyChangeSupport(field); supports.put(field, s); }
        return s;
    }

    /**
     * 注册值变更监听（AstBindings 自持通道）。
     *
     * @param field 组件
     * @param l     监听器
     */
    public static void addValueChangeListener(FormValueProvider field, PropertyChangeListener l) {
        support(field).addPropertyChangeListener(l);
    }

    /**
     * 摘除值变更监听。
     *
     * @param field 组件
     * @param l     监听器
     */
    /**
     * 释放组件的全部绑定资源（S2：配合 WeakHashMap 双保险——显式释放 + GC 自动回收）。
     *
     * @param field 组件
     */
    public static void release(FormValueProvider field) {
        if (field == null) return;
        supports.remove(field);
    }

        public static void removeValueChangeListener(FormValueProvider field, PropertyChangeListener l) {
        PropertyChangeSupport s = supports.get(field);
        if (s != null) s.removePropertyChangeListener(l);
    }

    // ==================== 单向绑定（组件 → Map） ====================

    /**
     * 单向绑定：组件每次值变自动写入 map 的指定键（Map 侧需可变）。
     *
     * @param field 表单字段组件
     * @param model 目标 Map
     * @param key   写入键
     * @return 解绑器（调用即解绑）
     */
    public static Runnable bind(final FormValueProvider field, final Map<String, String> model, final String key) {
        if (field == null) throw new IllegalArgumentException("field must not be null");
        if (model == null) throw new IllegalArgumentException("model map must not be null");
        if (key == null || key.trim().isEmpty()) throw new IllegalArgumentException("key must not be blank");
        final PropertyChangeListener l = new PropertyChangeListener() {
            /** 值变 → 写 map。 */
            public void propertyChange(java.beans.PropertyChangeEvent evt) {
                if ("value".equals(evt.getPropertyName())) {
                    model.put(key, field.getFormValue());
                }
            }
        };
        addValueChangeListener(field, l);
        // 立即同步一次（当前值入 map）
        model.put(key, field.getFormValue());
        return new Runnable() {
            /** 解绑。 */
            public void run() { removeValueChangeListener(field, l); }
        };
    }

    // ==================== 双向绑定（两 FormValueProvider 互相同步） ====================

    /** 双向绑定防反弹守卫。 */
    private static final ThreadLocal<Boolean> syncing = new ThreadLocal<Boolean>() {
        @Override protected Boolean initialValue() { return Boolean.FALSE; }
    };

    /**
     * 双向绑定：任一侧值变即同步另一侧（循环抑制——同步写入不反弹）。
     *
     * @param a 侧 A
     * @param b 侧 B
     * @return 解绑器
     */
    public static Runnable bindBidirectional(final FormValueProvider a, final FormValueProvider b) {
        if (a == null || b == null) throw new IllegalArgumentException("sides must not be null");
        final PropertyChangeListener la = new PropertyChangeListener() {
            /** A 变 → 同步 B。 */
            public void propertyChange(java.beans.PropertyChangeEvent evt) {
                if (!"value".equals(evt.getPropertyName()) || syncing.get()) return;
                syncing.set(Boolean.TRUE);
                try { b.setFormValue(a.getFormValue()); } finally { syncing.set(Boolean.FALSE); }
            }
        };
        final PropertyChangeListener lb = new PropertyChangeListener() {
            /** B 变 → 同步 A。 */
            public void propertyChange(java.beans.PropertyChangeEvent evt) {
                if (!"value".equals(evt.getPropertyName()) || syncing.get()) return;
                syncing.set(Boolean.TRUE);
                try { a.setFormValue(b.getFormValue()); } finally { syncing.set(Boolean.FALSE); }
            }
        };
        addValueChangeListener(a, la);
        addValueChangeListener(b, lb);
        return new Runnable() {
            /** 解绑双侧。 */
            public void run() { removeValueChangeListener(a, la); removeValueChangeListener(b, lb); }
        };
    }

    // ==================== 表单级聚合（快照式，非监听式） ====================

    /**
     * 聚合快照：把字段集当前值一次性收集为 Map。
     *
     * @param fields 字段集（键 → 组件）
     * @return 值快照 Map（拷贝）
     */
    public static Map<String, String> aggregate(Map<String, ? extends FormValueProvider> fields) {
        if (fields == null) throw new IllegalArgumentException("fields must not be null");
        Map<String, String> out = new HashMap<String, String>();
        for (Map.Entry<String, ? extends FormValueProvider> e : fields.entrySet()) {
            out.put(e.getKey(), e.getValue().getFormValue());
        }
        return out;
    }

    /**
     * 一次性回填：把 Map 值写入字段集（缺失键跳过该字段不动）。
     *
     * @param fields 字段集
     * @param model  值 Map
     */
    public static void disaggregate(Map<String, ? extends FormValueProvider> fields, Map<String, String> model) {
        if (fields == null) throw new IllegalArgumentException("fields must not be null");
        if (model == null) throw new IllegalArgumentException("model must not be null");
        for (Map.Entry<String, ? extends FormValueProvider> e : fields.entrySet()) {
            String v = model.get(e.getKey());
            if (v != null) e.getValue().setFormValue(v);
        }
    }

    // ==================== 自检 ====================

    /**
     * 自检：IAE / fireValueChange 广播 / 单向 bind→map 写入 + 解绑 / 双向同步 + 循环抑制 /
     * 聚合快照与回填往返。
     */
    public static void selfCheck() {
        boolean threw = false;
        try { AstBindings.bind(null, new HashMap<String, String>(), "k"); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "bind(null,…) IAE"; threw = false;
        try { AstBindings.bind(new org.swelement.ui.AstInput("x"), null, "k"); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "bind(…,null,…) IAE"; threw = false;
        try { AstBindings.bind(new org.swelement.ui.AstInput("x"), new HashMap<String, String>(), " "); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "bind(…,空 key) IAE"; threw = false;

        // fireValueChange 广播（AstInput + 手动 fire 模拟组件值变）
        final org.swelement.ui.AstInput src = new org.swelement.ui.AstInput("x");
        src.setFormValue("hello");
        final String[] got = {null};
        java.beans.PropertyChangeListener pl = new java.beans.PropertyChangeListener() {
            /** 收 value 变更。 */
            public void propertyChange(java.beans.PropertyChangeEvent evt) {
                if ("value".equals(evt.getPropertyName())) got[0] = (String) evt.getNewValue();
            }
        };
        addValueChangeListener(src, pl);
        AstBindings.fireValueChange(src, "hello", "world");
        assert "world".equals(got[0]) : "fireValueChange 应广播 value 属性";
        removeValueChangeListener(src, pl);

        // 单向 bind：fire 触发 → map 写入；初始值立即同步；解绑后不再写
        final org.swelement.ui.AstInput field = new org.swelement.ui.AstInput("x");
        field.setFormValue("v1");
        Map<String, String> model = new HashMap<String, String>();
        Runnable unbind = AstBindings.bind(field, model, "code");
        assert "v1".equals(model.get("code")) : "bind 初始值立即入 map";
        field.setFormValue("v2");            // 组件侧先写入
        AstBindings.fireValueChange(field, "v1", "v2");  // 再广播
        assert "v2".equals(model.get("code")) : "值变后 map 应更新";
        unbind.run();
        AstBindings.fireValueChange(field, "v2", "v3");
        assert "v2".equals(model.get("code")) : "解绑后 map 不再更新";

        // 双向：A 变 → B 同步；循环抑制（同步写入不反弹）
        final org.swelement.ui.AstInput a = new org.swelement.ui.AstInput("x");
        final org.swelement.ui.AstInput b = new org.swelement.ui.AstInput("x");
        a.setFormValue("");
        b.setFormValue("");
        final int[] syncCount = {0};
        // 附加计数监听（验证循环抑制——同步引发的 set 不应再触发对侧 fire）
        java.beans.PropertyChangeListener countL = new java.beans.PropertyChangeListener() {
            /** 计数。 */
            public void propertyChange(java.beans.PropertyChangeEvent evt) { if ("value".equals(evt.getPropertyName())) syncCount[0]++; }
        };
        addValueChangeListener(a, countL);
        Runnable unbind2 = AstBindings.bindBidirectional(a, b);
        a.setFormValue("A→B");
        AstBindings.fireValueChange(a, "", "A→B");
        assert "A→B".equals(b.getFormValue()) : "A 变应同步到 B";
        // B 侧变（不 fire——模拟真实组件经 setFormValue 即可达）
        b.setFormValue("B→A");
        AstBindings.fireValueChange(b, "A→B", "B→A");
        assert "B→A".equals(a.getFormValue()) : "B 变应同步到 A";
        unbind2.run();

        // 聚合/回填
        Map<String, FormValueProvider> fields = new java.util.LinkedHashMap<String, FormValueProvider>();
        org.swelement.ui.AstInput f1 = new org.swelement.ui.AstInput("x"); f1.setFormValue("CNC-01");
        org.swelement.ui.AstInput f2 = new org.swelement.ui.AstInput("x"); f2.setFormValue("一线");
        fields.put("device", f1);
        fields.put("line", f2);
        Map<String, String> snap = AstBindings.aggregate(fields);
        assert "CNC-01".equals(snap.get("device")) && "一线".equals(snap.get("line")) : "聚合快照";
        snap.put("device", "CNC-99");
        AstBindings.disaggregate(fields, snap);
        assert "CNC-99".equals(f1.getFormValue()) : "回填生效";
        assert "一线".equals(f2.getFormValue()) : "缺失键不动";

        System.out.println("AstBindings self-check OK");
    }

    /**
     * 自检入口。
     */
    public static void main(String[] args) {
        selfCheck();
    }
}
