# v1.5.7 主题链路排查记录

> 对象：APIBalance `main`，排查起点 `d12d559`，后续修复未发布。

## 一、主题是怎么落到界面上的

1. `ThemePrefs` 保存风格、手选强调色、自动深色时段。
2. `ThemeManager.themeId()` 合并风格、`AndroidThemeManager`、隐藏主题开关，得到最终主题 id。
3. `ThemeManager.spec()` 从 `ThemeCatalog` 取基础色板，再叠加手选 accent 和实验性 MD3。
4. `ThemeManager.themeRes()` 给 Activity 套平台 style；`ThemeUtils.apply(view)` 递归刷整棵视图树。
5. `MainActivity.onResume()` 用 `themeSignature()` 判断主题是否变化：变了就 `recreate()`，没变就对 `R.id.container` 重新刷一遍。
6. 各 Fragment / Dialog / 自定义 View 再补自己的动态控件颜色。

## 二、这次定位到的真实问题

### 1. 主题色 token 没有被颜色角色表识别

`ThemeColorMap` 原来只覆盖默认紫色、Material You 和少数几个颜色。粉色主题的 `#FFF0F6`、`#FFE3EF`、`#FFE9F2`、`#FFD6E7`、`#C2185B`、`#4A1F33`、`#8A4B68` 等没有对应角色。

后果：这些颜色作为背景/文字出现时会被当成“未知颜色”原样保留。换到别的主题后，页面里就会残留上一套粉色 token，反之亦然。

修复：补齐粉色 token 和手选强调色的背景/文字角色映射，并加了单元测试。

### 2. 一次性 `ColorFilter` 不受通用刷色器管理

设置首页原来只对分类图标调用一次 `setColorFilter(accent)`。`ThemeUtils.apply()` 看不到 `ColorFilter`，所以 Activity 不重建、只重新刷视图树时，图标会一直停在旧颜色上。

修复：给图标加 `tag_theme_icon` 标记，`ThemeUtils.paintIcon()` 每次刷树时按当前 accent 重新着色；新增 `ThemeUtils.tintIconAccent()` 统一处理。

### 3. 设置详情页把所有 ImageView 都刷成同一个强调色

`SettingsFragment.applyIconAccent()` 会递归把所有 ImageView 刷成 accent，覆盖掉分类图标的深浅阶梯，也会把返回箭头、状态图标一起染色。

修复：移除全局递归着色，只保留 `applyGroupFilter()` 对设置行图标的分类色阶；返回箭头单独用正文色。`onResume()` 重新刷整页和分类图标，主题中心返回时不再依赖 Activity 重建。

### 4. 引导页只刷了背景和主按钮

`OnboardingActivity` 只做了两件事：把根布局背景改成 `sectionBg`、把主按钮渐变改成 accent。XML 里的输入框、次要按钮、文字仍是默认紫白，动态创建的步骤卡片也没有刷色。

这就是“粉色背景 + 紫色/默认色控件”的直接原因。

修复：`onCreate()` 对根布局做完整 `ThemeUtils.apply()`；`showStep()` 对每个动态页再刷一次；欢迎页三张卖点改成整行卡片，避免左侧零散排列。

### 5. mask-only ripple 被当成了内容层

项目里的 `bg_ripple_*` 都只有 `<item android:id="@android:id/mask">`，没有内容层。`ThemeUtils.copy()` 原来把第一层当作 content 复制，结果列表行被画成一块块不透明的白色圆角卡片；深色/粉色主题下尤其突兀。

修复：识别单层 RippleDrawable，保留透明内容，只把 ripple 颜色换成当前 accent。列表行恢复透明，只留按压反馈。

### 6. 24 小时选择器布局和滚动

旧版本 24 个选项是单列 48dp 行，超出屏幕；当前版本虽然改成网格，但选中项 `getTop()` 只取到它在所在网格行里的位置，滚动会偏到顶部。

修复：改成四列紧凑网格，行高 38dp；选中项滚动时逐层累加父容器 offset，并留出 40dp 顶部余量。

### 7. 分享卡片配色弹窗缺少颜色预览

原来 `UiDialog.showPicker()` 只显示 8 行文字，颜色名和实际颜色对不上，弹窗又高又灰。

修复：新增 `UiDialog.showPalettePicker()`，两列卡片，每项带 26dp 颜色圆点、选中描边和强调色容器；分享页接入这套选择器。

### 8. 崩溃页是独立的硬编码浅色页面

`CrashActivity` 正常崩溃页全部用代码写死浅色背景、白色卡片和默认紫色按钮，主题切换后完全脱节。

修复：正常崩溃页构建完成后也走一次 `ThemeUtils.apply()`；紧急备份页保留独立的深色警示配色，避免主题影响可读性。

## 三、仍然保留的硬编码（有意为之）

- 服务商品牌图标、分享卡片里的 8 套配色、崩溃紧急页的红色警示色：属于内容/品牌/安全语义，不跟随应用主题。
- 二维码、分享图预览：生成图片需要固定颜色，不参与视图树刷色。
- `values/colors.xml` 仍是默认 Material 色值：作为 XML 初始值，运行时由 `ThemeUtils` 覆盖；这是现有引擎的工作方式，不是漏刷。

## 四、复验清单

- 粉色主题：设置首页、设置详情、引导页、分享页、崩溃页。
- 深色主题 + 手选强调色：重点看返回箭头、分类图标、主按钮、输入框、列表行。
- 24 小时选择器：选中 0:00、12:00、23:00 各滚一次。
- 分享卡片配色：8 个选项都能选中并立即预览。
- 从主题中心返回：不重建 Activity 的情况下，设置首页图标也要变。
