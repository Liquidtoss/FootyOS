# FootyOS

FootyOS is a local-first Android performance system for footballers. It combines nutrition, athletic development, football skill training, match review, progress tracking, reminders, and calendar integration.

## Current product goals

- Make the daily plan obvious.
- Track body-weight and nutrition progress without sacrificing football performance.
- Build strength, speed, durability, and technical skill around the user's actual match schedule.
- Keep user data local by default.
- Make reminders open the exact FootyOS destination they refer to.
- Integrate with device calendars without requiring a cloud account.

## Android stack

- Kotlin with Android Gradle Plugin built-in Kotlin support
- Jetpack Compose and Material 3
- Lifecycle-aware ViewModels and `StateFlow`
- Room for structured performance data
- DataStore for lightweight user settings
- AlarmManager + notifications for local reminders
- `CalendarContract` intents for calendar interoperability

The project follows Android's recommended layered architecture: UI state is exposed by ViewModels, repositories own data access, and Android framework integrations are kept behind dedicated classes.

## Build

CI uses Android Gradle Plugin 9.3, Gradle 9.5, JDK 17, compile SDK 36, and target SDK 36. API 36 is the stable baseline; newer Android preview SDKs should be validated in a separate preview job rather than blocking the production build.

```bash
gradle test
gradle :app:assembleDebug
```

The GitHub Actions workflow uploads a debug APK artifact after successful builds. Each of those has a key of its own, so it never updates an app that is already on a phone. `tools/demo.sh` builds one that does.

## Tests

`gradle test` runs the unit tests. The tests in `app/src/androidTest` drive the real screens and need an emulator or a phone:

```bash
gradle :app:connectedDebugAndroidTest
```

- They empty the app's stored data on the device they run on.
- `RemindersTest` needs the notification permission not to be granted yet when it starts. A fresh install has it so. Otherwise run `adb shell pm revoke app.footyos android.permission.POST_NOTIFICATIONS` first.
- `LooksTest` measures text contrast and tap sizes on every screen in light and dark. It needs Android 14 or newer and is skipped below that.
- `FieldTest` turns the screen and changes how long animations last, and puts both back. Small screens and large text are only how it shows the app.
- `LooksTest` and `NavigationSmokeTest` leave pictures of the screens on the device. See [the checks of the field](docs/field-drills-checks.md).
- Nothing calls the network. The photo estimate is tested against a stand-in for Google's service.

## Screens

The app has four tabs in a bar at the bottom. A tap in the bar or a swipe left or right leads from one to the next.

- **Today** shows the day's session with one button that opens it, what is left to eat, the week with today marked, and the newest weight. A button on it opens **Your week**: the seven days of the plan, a reminder switch for each, and "Add to calendar". A swipe up, or "Drills on the field", pulls the view back to the whole soccer field, with eleven drills standing where they start. They can be narrowed to Shoot, Dribble, Pass or Receive. A tap on one shows its run, where it is useful and how it is done, on either side of the field where it has two, and with a clip where the build has one.
- **Train** has a switch for its three pages: Ball, Power and Upper. It opens on the session that comes next. Ball is the winger session with a clip for each move, and "Log a match". Power and Upper are the gym sessions, as a list with "Start guided" and "Just log". The guided player takes the whole screen and ends on a finish page. See [the gym sessions](docs/training-guided.md) and [movement clips](docs/movement-clips.md).
- **Food** shows what is left to eat as one number, today's meals, and three ways to add one: "Photograph a meal", "Choose photo" and "Type it in". See [photo nutrition](docs/photo-nutrition.md).
- **Progress** shows the weight trend, the sprint and jump tests, and the last matches, with "Add a weigh-in", "Add a test" and "Log a match".

The week and the match review lie over the page they were opened from, with a Back button and without the bar. The match review has steppers for goals, assists and minutes, seven ratings that stay empty until they are touched, and one note. A match in the list on Progress opens again with what was stored.

Back closes a cover first, then leads to Today, then leaves the app. On Today it closes an open drill first, then leads from the field to the first screen. Leaving a running exercise or an unsaved match review or meal estimate asks first.

A reminder comes 30 minutes before a session with a set time and at 9 am on the other days, every week, for each day switched on in Your week. It arrives at its time when the phone is in use, and may be later when the phone lies idle. Switching one on asks for the notification permission where Android needs it. If that is refused, the switch stays off and a message says where to allow it.

The screens follow the phone's light or dark setting, and its setting for animations.

## Deep links

FootyOS accepts:

- `footyos://open/today`: the Today tab
- `footyos://open/nutrition`: the Food tab
- `footyos://open/training`: Train, on the gym session that comes next
- `footyos://open/training/upper` and `footyos://open/training/power`: Train, on that gym session
- `footyos://open/soccer`: Train, on the ball session
- `footyos://open/progress`: the Progress tab
- `footyos://open/schedule`: Your week

These links are used by notifications and can be embedded in calendar events.

## Privacy direction

FootyOS is intentionally local-first. A future public release can add opt-in backup or Health Connect support without making accounts or remote storage mandatory.

## Development

The native app is currently an early private build. The immediate priorities are:

1. Stabilize CI and APK delivery.
2. Complete exercise logging and form-reference screens.
3. Add editable weekly schedules and calendar sync.
4. Add automated calorie-trend recommendations.
5. Add charts, adherence, streaks, and richer match analytics.
6. Generalize onboarding for users beyond the original training profile.
