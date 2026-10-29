# 动画引擎

## 架构

```
AnimationClock（全局唯一时钟）
  ├── 每 16ms tick（javax.swing.Timer）
  ├── 驱动所有活跃 Animator
  └── 空闲时自动停止（零 CPU 占用）

Animator（单动画实例）
  ├── from → to 插值
  ├── Easing 缓动函数
  ├── Listener.update(float) 回调
  └── onComplete Runnable

AnimationManager（组件级通道注册表）
  ├── register(name, duration, easing)
  ├── goTo(name, target) → 驱动到目标
  └── getProgress(name) → paint 读取
```

## 关键设计决策

1. **全局时钟而非每组件 Timer**——N 个组件只有 1 个 Timer，空闲时归零
2. **通道注册而非直接回调**——组件 paint 只读进度，动画重绘由 repaint() 触发
3. **Easing 函数式接口**——`Easing::easeOut` 方法引用，零对象分配

## 三档时长 Token

| Token | 时长 | 场景 |
|---|---|---|
| `getAnimFast()` | 150ms | hover / tooltip |
| `getAnimBase()` | 200ms | 按钮 / 开关 |
| `getAnimSlow()` | 300ms | 弹层 / 入场 |
| `getAnimDrawIn()` | 600ms | 图标画入 |

## 全局禁用

```java
Animator.setAnimationsEnabled(false);   // 或 -Dswelement.animation=false
// 所有动画直落终态，无中间帧
```
