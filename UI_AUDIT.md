# FinTrack UI and functionality audit

Audited on 2026-11-28 against `main` at `e368d7e` (plus the uncommitted "Continue without an account on sign-up" change).
Checked against Material 3 guidance and WCAG 2.1 AA (contrast 4.5:1 for text, 3:1 for large text and UI parts; 48dp touch targets; labelled controls).
Paths are relative to `app/src/main/java/com/fintrack/app/`.

## Fixed

### Accessibility and theme
| # | Finding | Fix |
|---|---------|-----|
| U1 | White text on the brand green `#2ECC71` is ~2:1 contrast, below even the 3:1 large-text minimum. Used by almost every button. | The light theme's primary is now `#1E8449` (4.8:1 with white). The dark theme keeps `#2ECC71` with near-black text on it. The 72 direct uses of `FinTrackGreen` in screens now use `MaterialTheme.colorScheme.primary`, so they follow the theme. |
| U2 | Light-mode secondary text `#95A5A6` on white is 2.6:1. | Now `#5F6B7A` (5.4:1). Field outlines are a little darker so the field edge is visible. Light-mode error/expense red goes from `#E74C3C` (3.8:1) to `#C0392B` (5.4:1). |
| U3 | Colour roles that weren't set fell back to Material's baseline purple, which tinted dialogs, switches, chips and the avatar picker purple. | `core/ui/theme/Theme.kt` now sets every surface, container and outline role. |
| U4 | Status/navigation bar icons followed the phone's dark mode, not the in-app theme. Choosing "Light" on a dark-mode phone gave white icons on white. | `FinTrackTheme` sets the bar icon appearance from the in-app theme. |
| U5 | Weekly Spending card: lilac text on the blue–purple gradient was ~2:1. | The gradient is a little deeper, with white text. |
| U6 | `ClickableText` links ("Forgot Password?", "Create an account", "Log In", "View All") had tiny touch targets and TalkBack didn't announce them as buttons. | Replaced with `TextButton`. |
| U7 | Icons next to their own text label had a description too, so TalkBack read everything twice. The password toggle was announced as "Toggle password visibility". | Decorative icons are silent. The toggle says "Show password" or "Hide password". The avatar says "Open profile menu". |

### Forms
| # | Finding | Fix |
|---|---------|-----|
| F1 | Login, sign-up and reset-password fields had no email/password keyboard, and the keyboard's Next/Done did nothing. | Email and password keyboard types. Next moves to the next field; Done/Send submits. |
| F2 | Money fields used `KeyboardType.Number`, which hides the "." key on some keyboards. Typing "1,500" made the amount invalid on save. | Decimal keyboard on every money field. Add/Edit transaction and recurring amounts drop separators and keep at most 2 decimals (`core/util/MoneyFormat.kt`). |
| F3 | Editing an amount showed `1500.0`, and large amounts showed as `1.0E7`. | Edit forms show `1500` / `1500.5` (`amountForInput`). |
| F4 | Amount was the 6th field on Add Transaction. | It's now the first field. |
| F5 | Profile setup prefilled the name "John Doe", which got saved if you tapped through. The screen didn't scroll, so the keyboard could cover the buttons. | The name starts empty (or uses your Google name). The screen scrolls and gets out of the keyboard's way. |
| F6 | Profile phone field had no phone keyboard. Phone-only profiles saw an empty, disabled email field. | Phone keyboard. The email field is hidden when there's no email. |

### Behaviour bugs
| # | Finding | Fix |
|---|---------|-----|
| B1 | **Recurring transactions never repeated.** Rules were saved, but nothing created the repeat entries. | New `RecurringTransactionWorker` runs daily and at app start. It adds each occurrence that has come due (monthly dates clamp to month end without drifting). Each entry gets an ID built from the rule's content and date, so two synced phones write the same entry instead of a duplicate. Rules that existed before this change repeat from their next due date; past ones aren't back-filled. Uses a Room migration (v2 → v3). Unit tests: `RecurrenceScheduleTest`. |
| B2 | Editing a recurring transaction always opened an empty form: the list passed the category name and the edit screen looked it up by ID. | Passes the ID. |
| B3 | Each cloud pull added the same recurring rules again (part of AUDIT.md H5). | The pull skips rules this phone already has. |
| B4 | Tapping Save twice on Add Transaction saved it twice. A failed save left the spinner running forever. The same error message wouldn't show a second time. | Double taps are ignored, failures show a message, and errors clear once shown. The same applies to Edit Recurring and "Continue without an account". |
| B5 | Phone-only and sync-off users got pull-to-refresh with a false "Synced" banner, and the "You are offline" banner. | Both only appear when cloud sync is on. |
| B6 | Home's spending grid was a fixed-height grid nested in the scrolling page: it clipped content and had its own inner scroll. | Plain two-column rows. |
| B7 | Home: recent transactions couldn't be tapped, there was no empty state, and a blank description showed an empty title. | Rows open the transaction. There's an empty state, and the category name is shown when there's no description. |
| B8 | The weekly card showed "↑ 0%" when there was no previous week. | The badge is hidden in that case. |
| B9 | The drawer showed "user@example.com" for profiles without an email, plus a meaningless "online" dot. | Both removed. |
| B10 | Money was formatted three different ways ("1500.00", "1,500.00", "1,500"), and the recurring list was hard-coded to "Ksh". Budget, debt and goal notifications showed amounts in dollars ("$12,000"). | One formatter (`formatMoney`) with the chosen currency on every screen and in every notification. M-Pesa amounts (fees notification, merchant totals) always use Ksh, since M-Pesa is charged in shillings. |

### Buttons that did nothing
| # | Where | Fix |
|---|-------|-----|
| D1 | Profile setup: Edit / Upload / Gallery photo buttons | Replaced with the app's existing avatar picker; the chosen avatar is saved. |
| D2 | Sign-in methods: "Edit" email (when a password was set) | Removed (changing email isn't built). |
| D3 | Sign-in methods: "Change" password | Opens the reset-password screen. |
| D4 | Help & Support: "support@fintrack.com" contact row | Removed (placeholder address). |
| D5 | Biometric lock screen: "Trouble logging in?" | Removed ("Use PIN Code instead" is right above it). |
| D6 | Settings: "Sign-in Methods" shown to phone-only profiles | Only shown when there's an account. |

### Confirmations added
- Log out (one tap used to sign you out).
- Delete a recurring transaction.

## Recommended, not done
- **Strings aren't in `strings.xml`** (0 uses of `stringResource`). Needed before any translation. A large mechanical change best done on its own.
- **Default theme is Dark** (`LocalAuthManager.themePreference` falls back to `"Dark"`). Android guidance is to follow the system setting. I didn't change it because it would flip the look for everyone who never chose a theme.
- **Errors use Toasts** (24 places). Snackbars are the Material pattern and can carry a Retry action.
- **`collectAsState` instead of `collectAsStateWithLifecycle`** in ~90 places. Flows keep collecting while the app is in the background.
- **Hand-styled text sizes** (`fontSize = 18.sp`, 56 places) instead of typography styles. They still scale with the system font size, but they drift from the type scale.
- **No autofill hints on login fields.** Compose BOM `2024.09.00` predates the `contentType` semantics; upgrading the BOM would enable password-manager autofill.
- A deleted auto-generated recurring entry can come back if a second synced phone generates the same occurrence later (same ID). Rare. A full fix needs the recurring sync redesign from AUDIT.md H5.
