package org.swelement.framework.util;

import java.util.function.Consumer;
import java.util.function.Function;

import org.swelement.core.WeakListenerList;

/**
 * 文本组件功能 API 支撑（2026-11-05 批二）——变更监听多播 + 失焦校验器，
 * {@code AstInput} / {@code AstInputNumber} / {@code AstTextArea} 三件共用单份实现。
 *
 * <p>组件接线约定：</p>
 * <ul>
 * <li>内嵌文本件 Document 变化钩 → {@link #fireChange}（多播 + 校验红时改字即时复验消红）</li>
 * <li>失焦（非 temporary）→ {@link #validateOnBlur}</li>
 * <li>程序即时校验 → {@link #validateNow}（invalid 置位经组件注入的 setter，尊重各件红框实现）</li>
 * </ul>
 *
 * <p>口径：变更监听弱引用（匿名 lambda 无外部引用会被 GC 后静默失效，请保持引用）；
 * 「即时复验消红」仅作用于<b>校验器置位</b>的红（invalidByValidator 标志）——外部手动
 * {@code setInvalid(true)} 的红不随输入被清（不越权代管外部语义）。</p>
 */
public final class TextFieldSupport {

    private final WeakListenerList<Consumer<String>> listeners = new WeakListenerList<Consumer<String>>();
    private Function<String, String> validator;
    /** 最近一次校验错误（null = 通过或未校验）。 */
    private String lastError;
    /** 当前 invalid 态是否由校验器置位（即时复验消红的管辖判定）。 */
    private boolean invalidByValidator;

    /**
     * 注册变更监听（任何文本变化——键入或程序 setText——经组件 Document 钩多播新文本）。
     *
     * @param l 监听器（null 抛 IllegalArgumentException）
     */
    public void addChangeListener(Consumer<String> l) {
        if (l == null) throw new IllegalArgumentException("listener must not be null");
        listeners.add(l);
    }

    /**
     * 注销变更监听。
     *
     * @param l 此前注册的监听器
     */
    public void removeChangeListener(Consumer<String> l) { listeners.remove(l); }

    /**
     * 设置校验器（null 清除）：输入失焦与 {@link #validateNow} 时执行，
     * 返回非 null 视为错误消息 → 组件红框置位；null 通过 → 红框清除（仅清校验器自己的红）。
     *
     * @param v 校验器 Function&lt;文本, 错误消息或 null&gt;
     */
    public void setValidator(Function<String, String> v) { this.validator = v; }

    /**
     * 最近一次校验错误（null = 通过或尚未校验）。
     *
     * @return 错误消息或 null
     */
    public String getValidationError() { return lastError; }

    /**
     * 文本变化落点（组件 Document 钩调用）：多播新文本；若当前红由校验器置位，
     * 即时复验（改字立刻消红/换消息，不等失焦）。
     *
     * @param text          新文本
     * @param invalidSetter 组件 invalid 置位口（如 {@code this::setInvalid}）
     */
    public void fireChange(String text, Consumer<Boolean> invalidSetter) {
        for (Consumer<String> l : listeners.snapshot()) l.accept(text);
        if (invalidByValidator && validator != null) validateNow(text, invalidSetter);
    }

    /**
     * 失焦校验落点（组件 FocusListener 调用，temporary 丢失由调用方过滤）：未设校验器时 no-op。
     *
     * @param text          当前文本
     * @param invalidSetter 组件 invalid 置位口
     */
    public void validateOnBlur(String text, Consumer<Boolean> invalidSetter) {
        if (validator == null) return;
        validateNow(text, invalidSetter);
    }

    /**
     * 程序即时校验：执行校验器 → 置/清红 → 返回通过与否。
     *
     * @param text          待校验文本
     * @param invalidSetter 组件 invalid 置位口
     * @return true 通过（或未设校验器）；false 校验失败
     */
    public boolean validateNow(String text, Consumer<Boolean> invalidSetter) {
        lastError = validator == null ? null : validator.apply(text);
        invalidByValidator = lastError != null;
        invalidSetter.accept(Boolean.valueOf(invalidByValidator));
        return !invalidByValidator;
    }
}
