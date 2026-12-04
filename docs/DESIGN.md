---
name: "Voca Smart — Minimalist English Learning"
description: "Hệ thống thiết kế trẻ trung, tối giản với sắc xanh ngọc lục bảo tươi mới, phông chữ hình học hiện đại và cấu trúc lưới thoáng đãng cho ứng dụng học tiếng Anh."
---

## Overview

Voca Smart mang đến trải nghiệm học tiếng Anh nhẹ nhàng, tập trung và đầy hứng khởi cho sinh viên và người đi làm. Giao diện đi theo phong cách **Minimalism** kết hợp **Tonal Layering**: nền sáng dịu mắt, khoảng trắng hào phóng, các thẻ thông tin bo tròn mềm mại và điểm nhấn xanh ngọc lục bảo (`#006948`) tạo cảm giác tiến bộ mỗi ngày mà không gây rối mắt hay áp lực.

## Colors

Bảng màu sử dụng xanh ngọc lục bảo làm màu chủ đạo (`primary`) để thể hiện sự tập trung và tăng trưởng, kết hợp sắc vàng hổ phách (`tertiary`) làm điểm nhấn cho chuỗi ngày học (streak) và các mốc hoàn thành. Nền sáng ngả xanh nhẹ (`surface: #F5FBF5`) giúp giảm mỏi mắt khi đọc từ vựng và ngữ pháp trong thời gian dài.

```yaml
colors:
  accent: "#F59E0B"
  success: "#059669"
  light:
    primary: "#006948"
    on-primary: "#FFFFFF"
    primary-container: "#00855D"
    on-primary-container: "#F5FFF7"
    secondary: "#3E6753"
    on-secondary: "#FFFFFF"
    secondary-container: "#C0EDD3"
    on-secondary-container: "#446D58"
    tertiary: "#825100"
    on-tertiary: "#FFFFFF"
    tertiary-container: "#A36700"
    on-tertiary-container: "#FFFBFF"
    error: "#BA1A1A"
    on-error: "#FFFFFF"
    error-container: "#FFDAD6"
    on-error-container: "#93000A"
    background: "#F5FBF5"
    on-background: "#171D19"
    surface: "#F5FBF5"
    surface-dim: "#D5DCD6"
    surface-bright: "#F5FBF5"
    surface-container-lowest: "#FFFFFF"
    surface-container-low: "#EFF5EF"
    surface-container: "#E9EFE9"
    surface-container-high: "#E4EAE4"
    surface-container-highest: "#DEE4DE"
    on-surface: "#171D19"
    surface-variant: "#D8E6DC"
    on-surface-variant: "#3D4A42"
    outline: "#6D7A72"
    outline-variant: "#BCCAC0"
    inverse-surface: "#2C322E"
    inverse-on-surface: "#ECF2EC"
    inverse-primary: "#68DBA9"
  dark:
    primary: "#68DBA9"
    on-primary: "#003825"
    primary-container: "#25A475"
    on-primary-container: "#002114"
    secondary: "#A4D0B8"
    on-secondary: "#0C3726"
    secondary-container: "#28513E"
    on-secondary-container: "#97C2AA"
    tertiary: "#FFB95F"
    on-tertiary: "#472A00"
    tertiary-container: "#CA8100"
    on-tertiary-container: "#2B1800"
    error: "#FFB4AB"
    on-error: "#690005"
    error-container: "#93000A"
    on-error-container: "#FFDAD6"
    background: "#0F1511"
    on-background: "#DEE4DE"
    surface: "#0F1511"
    surface-dim: "#0F1511"
    surface-bright: "#343B37"
    surface-container-lowest: "#0A0F0C"
    surface-container-low: "#171D19"
    surface-container: "#1B211D"
    surface-container-high: "#252B28"
    surface-container-highest: "#303632"
    on-surface: "#DEE4DE"
    surface-variant: "#3D4A42"
    on-surface-variant: "#BCCAC0"
    outline: "#87948B"
    outline-variant: "#3D4A42"
    inverse-surface: "#DEE4DE"
    inverse-on-surface: "#2C322E"
    inverse-primary: "#006C4A"
```

## Typography

Hệ thống chữ lấy cảm hứng từ Stitch: **Outfit** cho tiêu đề với nét hình học trẻ trung, **Inter** cho nội dung tiếng Việt và tiếng Anh rõ ràng ở mọi kích thước, và **JetBrains Mono** cho phiên âm IPA, chỉ số tiến độ và phím tắt.

```yaml
typography:
  display-lg:
    fontFamily: "Outfit"
    fontSize: 40px
    fontWeight: 700
    lineHeight: 48px
    letterSpacing: -0.75px
  display-lg-mobile:
    fontFamily: "Outfit"
    fontSize: 28px
    fontWeight: 700
    lineHeight: 34px
    letterSpacing: -0.5px
  headline-lg:
    fontFamily: "Outfit"
    fontSize: 28px
    fontWeight: 600
    lineHeight: 36px
    letterSpacing: -0.25px
  headline-md:
    fontFamily: "Outfit"
    fontSize: 22px
    fontWeight: 600
    lineHeight: 28px
    letterSpacing: -0.15px
  title-lg:
    fontFamily: "Outfit"
    fontSize: 18px
    fontWeight: 600
    lineHeight: 24px
    letterSpacing: 0px
  title-md:
    fontFamily: "Inter"
    fontSize: 16px
    fontWeight: 600
    lineHeight: 22px
    letterSpacing: 0px
  body-lg:
    fontFamily: "Inter"
    fontSize: 16px
    fontWeight: 400
    lineHeight: 24px
    letterSpacing: 0px
  body-md:
    fontFamily: "Inter"
    fontSize: 14px
    fontWeight: 400
    lineHeight: 20px
    letterSpacing: 0px
  label-lg:
    fontFamily: "Inter"
    fontSize: 14px
    fontWeight: 500
    lineHeight: 20px
    letterSpacing: 0px
  label-sm:
    fontFamily: "Inter"
    fontSize: 12px
    fontWeight: 500
    lineHeight: 16px
    letterSpacing: 0.2px
  mono-md:
    fontFamily: "JetBrains Mono"
    fontSize: 13px
    fontWeight: 500
    lineHeight: 18px
    letterSpacing: 0px
```

## Layout & Spacing

Bố cục sử dụng thanh điều hướng bên trái (240px trên desktop) kết hợp vùng nội dung chính giới hạn tối đa 1200px, chia lưới 12 cột linh hoạt với khoảng cách 24px giữa các khối. Thang đo khoảng cách dựa trên bội số của 4px để các thẻ và nút bấm luôn thẳng hàng.

```yaml
spacing:
  gutter-xs: 4px
  gutter-sm: 8px
  gutter-md: 16px
  gutter-lg: 24px
  gutter-xl: 32px
  section: 48px
  page-margin: 24px
```

## Elevation & Depth

Sử dụng phân tầng bề mặt (**Tonal layers**) kết hợp viền mảnh 1px (`outline-variant`) và đổ bóng cực nhẹ trên các thẻ tương tác chính như thẻ Flashcard hoặc nút CTA. Không dùng đổ bóng nặng hay hiệu ứng kính mờ phức tạp.

## Shapes

Ngôn ngữ hình khối mềm mại nhưng gọn gàng: các thẻ nội dung dùng bo góc `16px`, ô nhập liệu và thẻ phụ dùng `12px`, và các nút hành động chính (CTA) cùng thẻ trạng thái dùng dạng viên thuốc (`9999px`).

```yaml
rounded:
  sm: 6px
  DEFAULT: 12px
  md: 12px
  lg: 16px
  xl: 24px
  full: 9999px
```

## Motion & Micro-interaction

Chuyển động nhanh, dứt khoát và không gây phân tâm. Phản hồi khi di chuột hoặc bấm nút diễn ra trong 120ms, còn chuyển đổi trạng thái thẻ Flashcard hoặc mở bảng phụ diễn ra trong 220ms. Tôn trọng `prefers-reduced-motion` và chỉ anim trên `transform`, `opacity` và màu sắc.

```yaml
motion:
  state-change:
    duration: 120ms
    delay: 0ms
    timingFunction: ease-out
  surface-enter:
    duration: 220ms
    delay: 0ms
    timingFunction: cubic-bezier(0.2, 0, 0, 1)
  surface-exit:
    duration: 150ms
    delay: 0ms
    timingFunction: cubic-bezier(0.3, 0, 1, 1)
```

## Voice & Content Strategy

- **Giọng văn**: Thân thiện, rõ ràng, khích lệ nhưng không sáo rỗng. Ví dụ: "Hôm nay bạn có 18 từ cần ôn" thay vì "Hãy chinh phục đỉnh cao tiếng Anh ngay hôm nay!".
- **Viết hoa**: Sentence case cho tất cả tiêu đề, nút bấm và nhãn điều hướng tiếng Việt.
- **Nhãn nút bấm**: Bắt đầu bằng động từ chỉ hành động cụ thể ("Ôn tập ngay", "Thêm từ mới", "Luyện Shadowing").
- **Số liệu**: Dùng `tabular-nums` cho mọi chỉ số từ vựng, số ngày streak và phần trăm hoàn thành.

## Components

Component implementations live as individual HTML sticker sheet files in
`components/`. Each file contains the canonical, styled HTML components with
`<!-- COMPONENT: name -->` comment markers. Read each file before use.

- **Button** → `@components/button.html` — `button-primary`, `button-icon`, `button-with-icon`
- **Card** → `@components/card.html` — `card-elevated`, `card-action`, `card-interactive`, `card-interactive-2`
- **Chip** → `@components/chip.html` — `chip-action`, `chip-input`, `chip-with-icon`
- **Searchbar** → `@components/searchbar.html` — `searchbar-standard`, `searchbar-with-suggestions`
