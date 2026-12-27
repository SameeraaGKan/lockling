# Reel Blocker

A free Android app that blocks Instagram Reels and YouTube Shorts until you finish something. No accounts, no ads, no internet access.

## How it works

- Reels and Shorts are blocked by default.
- Add a task or start a Pomodoro. Every 5 minutes of work earns 1 minute of reels.
- Your minutes count down only while you watch, and whatever is left goes at midnight.
- While a timer is running, normal YouTube videos are blocked too.
- Tasks can repeat every day.
- Set a bedtime, and Reels and Shorts stay closed until morning.
- Prefer no tasks? Set a daily limit instead.
- A weekly chart shows how much you watched each day, and how much you finished and got blocked.
- For emergencies, you get 2 unlocks a week, 5 minutes each. A note you wrote to yourself shows up first.

And some less usual things:

- **Side quests:** out of reel time? Your padlock suggests something tiny from your own list.
- **Phone down:** focus with your phone on its face. Picking it up pauses the timer.
- **Your village:** focus grows flowers, trees and houses. It never shrinks.
- **What are you here for?** One slow breath and a question before reels open.
- **Craving map:** see which hours you get blocked most.
- **Buddy lock:** someone you trust holds the PIN for your bedtime and daily limit.

There are three pixel art looks: Pastel, Daytime and Arcade.

## Status

Not on the Play Store yet. YouTube is tested on a Samsung Galaxy M33 with Android 16. Instagram Reels blocking is written but has not been tested on a phone.

## Build it

You need JDK 17 or newer and the Android SDK (platform 36). The app runs on Android 10 and up.

```
./gradlew assembleDebug testDebugUnitTest
```

Install `app/build/outputs/apk/debug/app-debug.apk`, open the app, and follow the steps to turn on the Accessibility permission.

## Privacy

Nothing leaves your phone. Read the [privacy policy](https://sameeraagkan.github.io/reel-blocker/app/src/main/assets/privacy-policy.html).

## License and credits

The code is under the [MIT License](LICENSE). The font is not part of that: it is [Pixelify Sans](https://github.com/eifetx/Pixelify-Sans) with a redrawn "5", under the [SIL Open Font License](app/src/main/assets/PixelifySans-OFL.txt).
