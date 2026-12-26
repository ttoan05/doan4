# HomeService — Master Design System

> Generated directly from `ui-ux-pro-max` local CSV databases (`colors.csv`, `products.csv`, `ui-reasoning.csv`, `styles.csv`, `app-interface.csv`).

## Matched Profiles
- **Customer & Core Brand**: `colors.csv` #55 — **Home Services (Plumber/Electrician)** (*Professional blue + urgent orange*)
- **Provider (Trang Thợ) & Location Accent**: `colors.csv` #31 — **Hyperlocal Services** (*Location green + action orange*), `ui-reasoning.csv` #31 (*Conversion + Feature-Rich*)
- **Dark Mode Surface Scale**: `colors.csv` #24 — **Smart Home/IoT Dashboard** (*Dark slate `#0F172A` / `#1B2336` + high-contrast indicators*)
- **Style Direction**: `Minimalism & Swiss Style` + `Accessible & Ethical` (crisp hierarchy, subtle hairline borders, zero heavy shadows, WCAG AA ≥ 4.5:1 text contrast)

## Color Tokens

### Light Mode (`res/values/colors.xml`)
| Token | Hex | Role & Contrast |
|---|---|---|
| `primary` | `#1E40AF` | Brand Cobalt (Customer / Admin CTA) — **8.6:1** with `#FFFFFF` |
| `primary_dark` | `#1E3A8A` | Deep navy heading accent |
| `primary_container` | `#EFF6FF` | Soft ice-blue tint / active nav pill |
| `secondary` | `#059669` | Location / Online indicator dot & icon accent |
| `secondary_dark` | `#047857` | Provider CTA buttons with white text — **5.48:1** (WCAG AA pass; `#059669` is only 3.76:1) |
| `secondary_container` | `#ECFDF5` | Provider soft badge & active nav pill |
| `accent` | `#EA580C` | Urgent action orange (direct booking badge, featured highlight) |
| `accent_bg` | `#FFF7ED` | Soft orange pill background |
| `accent_fg` | `#9A3412` | High-contrast orange text on `accent_bg` — **6.7:1** |
| `background` | `#F8FAFC` | Airy slate-50 canvas |
| `surface` | `#FFFFFF` | Cards, toolbar, bottom nav |
| `outline_subtle` | `#E2E8F0` | 1dp card borders & hairlines |
| `on_surface` | `#0F172A` | Primary body & heading text |
| `on_surface_variant` | `#475569` | Secondary labels (**7.0:1** on white) |

### Dark Mode (`res/values-night/colors.xml`)
| Token | Hex | Role |
|---|---|---|
| `background` | `#0F172A` | Deep slate app canvas |
| `surface` | `#1B2336` | Elevated card & bar surface |
| `surface_variant` | `#272F42` | Subtle container / chip fill |
| `outline_subtle` | `#334155` | Hairline border |
| `on_surface` | `#F8FAFC` | Primary text |
| `on_surface_variant` | `#CBD5E1` | Secondary text |

## Interaction & Accessibility Rules (`app-interface.csv` & `pro-rules.md`)
1. **Vector icons only** — no emojis as navigation/control icons.
2. **Android touch target minimum**: `48dp × 48dp` with ≥ `8dp` gap.
3. **Clear pressed states**: `selectableItemBackground` / `selectableItemBackgroundBorderless` on clickable cards and icon buttons.
4. **Live updates**: `android:accessibilityLiveRegion="polite"` on dynamic unread badge counts and error banners.
5. **Decorative icons**: `android:contentDescription="@null"` alongside visible text.
6. **Tabular numbers**: `android:fontFeatureSettings="tnum"` on earnings, prices, and KPI counts.
7. **Bottom navigation**: ≤ 5 items with distinct active vs. inactive tint + pill indicator.
8. **Anti-patterns to avoid**: AI purple/pink gradients, low-contrast white text on `#059669`, hidden reviews, heavy multi-layer drop shadows.
