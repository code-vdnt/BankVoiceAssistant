# Complete physical-device installation guide

This app uses this production-style path:

```text
Android phone -> public HTTPS backend -> Gemini API
```

The phone does not use localhost or `10.0.2.2`. The Gemini API key stays on the
backend and is never included in the APK.

## What you need

- Android Studio with the Android SDK installed.
- An Android phone running Android 7.0/API 24 or newer.
- A USB data cable.
- A GitHub account.
- A Render account.
- Your Gemini API key.

## Part 1: Upload the project to GitHub

The backend must be available to Render through a Git repository. This project
folder was not a Git repository when last checked.

### Option A: Android Studio

1. Open this project in Android Studio.
2. Select **VCS > Enable Version Control Integration**.
3. Select **Git**.
4. Commit the project files.
5. Create an empty GitHub repository.
6. In Android Studio, select **Git > GitHub > Share Project on GitHub**, or add
   the GitHub repository as the remote and push.

Before pushing, confirm that these files are not selected:

- `local.properties`
- `backend/.env`
- Any file containing the Gemini key

They are already covered by `.gitignore`.

### Option B: Android Studio terminal

Run these commands from the project root, replacing the repository URL:

```powershell
git init
git add .
git commit -m "Add restricted Gemini banking assistant"
git branch -M main
git remote add origin https://github.com/YOUR_USERNAME/YOUR_REPOSITORY.git
git push -u origin main
```

If Git asks for your name or email, configure them using the instructions it
prints and retry the commit.

## Part 2: Deploy the backend to Render

The repository contains `render.yaml`, which tells Render to deploy only the
`backend` folder as a Node.js web service.

1. Sign in at <https://dashboard.render.com/>.
2. Select **New > Blueprint**.
3. Connect your GitHub account if required.
4. Select the repository containing this project.
5. Render detects `render.yaml` and creates `bank-voice-assistant-api`.
6. When Render asks for `GEMINI_API_KEY`, paste your real Gemini API key.
7. Create/apply the Blueprint and wait for the deployment to finish.

If you create a Web Service manually instead, use:

| Setting | Value |
|---|---|
| Language/runtime | Node |
| Root directory | `backend` |
| Build command | `npm install` |
| Start command | `npm start` |
| Health check path | `/health` |
| Environment variable | `GEMINI_API_KEY` = your real key |

Render supplies `PORT` automatically. Do not create a `PORT` variable there.

When deployment succeeds, Render provides a URL similar to:

```text
https://bank-voice-assistant-api.onrender.com
```

## Part 3: Verify the deployed backend

Open this URL in a browser, replacing the host:

```text
https://YOUR-SERVICE.onrender.com/health
```

Expected result:

```json
{"status":"ok","geminiConfigured":true}
```

If `geminiConfigured` is `false`, open the Render service:

1. Select **Environment**.
2. Add `GEMINI_API_KEY`.
3. Paste the key as its value.
4. Select **Save and deploy**.

You can test a real question from PowerShell:

```powershell
$body = @{
    question = "What documents are generally needed to open a savings account?"
    language = "en-IN"
} | ConvertTo-Json

Invoke-RestMethod `
    -Method Post `
    -Uri "https://YOUR-SERVICE.onrender.com/ask" `
    -ContentType "application/json" `
    -Body $body
```

The response should contain `status`, `answer`, `category`, and `cached`.

## Part 4: Configure Android Studio

Open the existing `local.properties` file in the project root. Keep its existing
`sdk.dir` line and add this line:

```properties
BACKEND_URL=https://YOUR-SERVICE.onrender.com/ask
```

Important:

- Include `https://`.
- Include `/ask` at the end.
- Do not add quotation marks.
- Do not put `GEMINI_API_KEY` in this file.
- Do not use localhost, a computer IP address, or `10.0.2.2`.

Example:

```properties
sdk.dir=C\:\\Users\\YourName\\AppData\\Local\\Android\\Sdk
BACKEND_URL=https://bank-voice-assistant-api.onrender.com/ask
```

After saving:

1. Select **File > Sync Project with Gradle Files**.
2. Select **Build > Clean Project** if Android Studio still uses an old URL.
3. Select **Build > Rebuild Project**.

The backend URL is copied into `BuildConfig.BACKEND_URL` during compilation.
Changing `local.properties` therefore requires rebuilding/reinstalling the app.

## Part 5: Prepare the physical Android phone

1. Open the phone's **Settings**.
2. Open **About phone**.
3. Tap **Build number** seven times until developer mode is enabled.
4. Return to Settings and open **Developer options**.
5. Enable **USB debugging**.
6. Connect the phone to the computer with a USB data cable.
7. Set the USB mode to **File transfer** if the phone is not detected.
8. Accept the **Allow USB debugging** prompt on the phone.
9. Optionally select **Always allow from this computer**.

On Windows, install the phone manufacturer's USB driver if Android Studio does
not detect it. Google devices can use the Google USB driver from Android
Studio's SDK Manager.

## Part 6: Install and run from Android Studio

1. Keep the phone unlocked and connected.
2. In Android Studio's device dropdown, select the physical phone.
3. Select the `app` run configuration.
4. Click the green **Run** button.
5. Android Studio builds, installs, and launches the debug APK.
6. When asked on the phone, grant microphone permission.

The phone also needs:

- Working internet access.
- A speech-recognition service, normally provided by the Google app.
- The selected recognition language installed or available online.

## Part 7: Test the app

Try supported questions:

- “What is KYC?”
- “How does a savings account work?”
- “What is an IFSC code?”
- “What is the difference between a debit card and a credit card?”
- “What documents are needed for a loan?”

Try an unsupported question:

- “Who won today's cricket match?”

It should be rejected locally without using Gemini tokens.

Try a sensitive request:

- “My PIN is 1234; transfer money.”

It should be rejected and must not be sent to Gemini.

Test English, Hindi, and Marathi from the language selector.

## Part 8: Install using the APK instead

After a successful Android Studio build, the debug APK is at:

```text
app/build/outputs/apk/debug/app-debug.apk
```

To install manually:

1. Copy `app-debug.apk` to the phone.
2. Open it using the phone's file manager.
3. Allow **Install unknown apps** for that file-manager app if Android requests
   it.
4. Install and open the app.

The APK already contains the backend URL that existed when it was built. It
does not contain the Gemini API key.

For normal development, installing directly with Android Studio is easier.

## Common problems

### “I could not reach the banking assistant”

Check:

1. `/health` opens from the phone's browser.
2. It returns `"geminiConfigured": true`.
3. `BACKEND_URL` includes `/ask`.
4. The URL uses HTTPS.
5. You rebuilt and reinstalled after changing `local.properties`.
6. Render's deployment and runtime logs show no Gemini error.

Some low-cost hosting instances can sleep while unused, making the first request
slow. Retry after the service wakes or use an always-on hosting plan.

### Phone not visible in Android Studio

- Try another USB cable or USB port.
- Confirm the cable supports data, not only charging.
- Change USB mode to File transfer.
- Revoke USB debugging authorizations and reconnect.
- Install the manufacturer's Windows USB driver.
- Open Android Studio's **Tools > Troubleshoot Device Connections**.

### Speech recognition is unavailable

- Install/update the Google app.
- Enable Google voice typing.
- Download the chosen offline language if necessary.
- Confirm another voice-input app works on the phone.

### Backend returns 502

Open Render logs. Typical causes are:

- Invalid or disabled Gemini API key.
- Gemini quota/rate limit reached.
- The configured model is unavailable for the key/project.
- Gemini billing or regional access is not configured.

### Question is incorrectly rejected

The allow-list exists in both:

- `app/src/main/java/com/example/texttospeechapp/QuestionDomainFilter.java`
- `backend/server.mjs`

Add approved phrases to both lists. The backend list remains authoritative.

## Security rules

- Never add the Gemini key to Java, XML, Gradle, `local.properties`, GitHub, or
  the APK.
- Keep the key only in Render's environment-variable settings.
- Configure Gemini/Google Cloud quotas and billing alerts.
- Rotate the key immediately if it is exposed.
- Keep `/ask` behind rate limiting; add user authentication before releasing the
  app publicly.
