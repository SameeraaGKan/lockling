# Play Store release

Everything to paste into Play Console. The pictures are in this folder.

## Build the file to upload

```powershell
powershell -ExecutionPolicy Bypass -File release.ps1
```

For every later release, first raise `versionCode` by 1 in `app/build.gradle.kts`.

## Store listing

**App name**

Lockling: Get your life back

**Short description**

Block Instagram Reels and YouTube Shorts until you finish something.

**Full description**

Opened your phone for one thing and lost an hour? Meet Lockling, the little padlock that guards your time.

Lockling closes Instagram Reels and YouTube Shorts until you finish something. The rest stays open: your messages, your feed and normal videos.

HOW IT WORKS
• Add a task or start a Pomodoro. 5 minutes of work earns 1 minute of reels.
• Your minutes only count down while you watch.
• Whatever is left goes at midnight, so every day starts fresh.
• While a timer runs, normal YouTube videos are closed too.

MORE THAN A "NO"
• Side quests: out of time? Your padlock suggests something tiny, like a glass of water.
• Phone down: focus with your phone on its face. Picking it up pauses the timer.
• Your village: focus grows flowers, trees and houses. It never shrinks.
• What are you here for? One slow breath and a question before reels open.
• Note to yourself: shows up when you reach for an emergency unlock.

MAKE IT YOURS
• Bedtime lock and daily limit
• Buddy lock: someone you trust holds the PIN
• A weekly chart, and a map of the hours you get blocked most
• Three pixel looks: Pastel, Daytime and Arcade

FREE AND PRIVATE
No ads, no account, nothing to buy. The app has no internet access, so nothing it saves can leave your phone. The code is open for anyone to read.

ABOUT THE ACCESSIBILITY PERMISSION
Lockling uses Android's AccessibilityService API to see which screen is open in Instagram and YouTube, to press Back or close the video when Reels or Shorts are blocked, and to show the padlock on top. It checks the names of the parts on screen, not your messages or what you type. It saves how long you watched and when it blocked you, only on your phone. It asks before it starts, and you can turn it off any time in Android's settings.

GOOD TO KNOW
Videos that play inside the normal Instagram feed are not blocked. An update to Instagram or YouTube can stop the blocking until Lockling is updated.

Lockling is not made by or connected to Instagram, Meta, YouTube or Google.

**Category:** Productivity. **Tags:** Productivity, Self-help, and Clock, alarm & timer

**Privacy policy:** https://sameeraagkan.github.io/lockling/app/src/main/assets/privacy-policy.html

**What's new:** First release. Say hi to your padlock!

## Accessibility declaration

- **Why does your app need it?** App functionality
- **Do you collect or share personal or sensitive data with it?** No. Nothing leaves the phone, and the app has no internet permission.
- **If it asks for a description:** Lockling closes Instagram Reels and YouTube Shorts when the user has no reel time left. It follows fixed rules: if a Reels or Shorts screen is open and there is no time left, it is the user's bedtime, or a focus timer is running, it presses Back or closes the video. During a focus timer it closes normal YouTube videos too. Android has no other way for an app to see that a Reels screen is open. It is not an accessibility tool and does not set `isAccessibilityTool`.

### The video

Google wants all of these in one short recording. Start with the app freshly installed and the permission off. Use a quiet account, because the feed will be visible.

1. Open Lockling from the home screen.
2. Scroll slowly through the whole "Blocking is off" text.
3. Tap **Not now**. Then tap **Turn on**, so the same text comes back.
4. Tap **I agree**, and turn on Lockling in Android's Accessibility settings.
5. Go back to the app and show that there is no reel time left.
6. Open YouTube and tap **Shorts**. It closes, and the padlock appears.

Upload it to YouTube as **Unlisted** and paste the link.

## Other questions in Play Console

- **Data safety:** collects no data, shares no data.
- **Ads:** none.
- **App access:** everything works without signing in.
- **Target age:** 13 and over.
- **Content rating:** answer No to violence, sexual content, gambling and sharing location. The app has no chat and no user content that others can see.
- **Government, financial or health app:** no.

## Message for testers

> Hey! I made a free app that blocks Reels and Shorts until you finish something, and I need testers before Google lets me publish it. Could you install it, keep it for 14 days in a row and actually use it? Android only. Send me the email address of your Google Play account and I'll send you the link. Please don't leave the test early, or the 14 days start over for you.
