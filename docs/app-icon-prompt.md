# API Tool 应用图标提示词

把下面这段英文提示词直接发给 GPT 生图即可；末尾附负向提示词。

## 主提示词（GPT Image / DALL·E）

> Create a 1024×1024 app icon for an Android developer tool called "API Tool". Visual direction: Microsoft Fluent 2 — calm, precise, enterprise, minimal; flat vector-style rendering with only subtle depth.
>
> Composition: a full-bleed deep charcoal background (#1F1F1F). In the center, one bold, simple geometric symbol that fuses a chat bubble with a terminal prompt and code brackets: a rounded-square speech bubble whose lower-right corner turns into a short ">_" prompt, with a clean "</>" bracket integrated beside or inside it. Keep it as ONE unified mark, 1.5–2 px optical stroke, soft rounded corners (~22% radius).
>
> Color: one accent, Fluent brand blue (#479EF5), a lighter blue highlight (#8AB4D8) and one small white highlight dot. A very restrained blue gradient is fine. The glyph must stay within the central 60% safe zone so Android adaptive-icon masks (circle, squircle) never crop it.
>
> No text, no words, no letters other than the ">_" and "</>" glyphs, no watermark, no border, no multiple icons. No photorealism, no 3D bevel or gloss, no glassmorphism, no neon cyberpunk, no purple gradient, no clutter, no tiny details. Must still read clearly at 48×48 px. Output a single 1024×1024 PNG with a full-bleed background.

## 负向提示词

> text, words, letters, watermark, border, photo, 3D render, bevel, gloss, glassmorphism, neon, purple gradient, rainbow, clutter, multiple icons, off-center, tiny details, low contrast, baked-in rounded mask

## 生成后替换（Android）

- 生成图裁成 1024×1024，保留 **四边出血** 的深灰背景（不要自带宽圆角）。
- 前景图形应位于中央约 60% 范围内，适配 Android adaptive icon 的安全区。
- 替换 `app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml` 与 `ic_launcher_round.xml` 引用的前景/背景资源，并更新对应的 drawable 资源；`AndroidManifest.xml` 的 `android:icon` 与 `android:roundIcon` 指向 `@mipmap/ic_launcher`。
