# Connecting the NOPE. forms to a Google Sheet

The sign-up page (`join.html`) and feedback form (`feedback.html`) send answers to a private Google Sheet. Until this is set up they run in **test mode** and save nothing.

It takes about 5 minutes, once.

1. Open your Google Sheet called **NOPE. sign-ups and feedback** (or make a new blank sheet with that name).
2. In the menu, click **Extensions → Apps Script**.
3. Delete everything in the code box, then paste in the whole of [`google-sheet-script.gs`](google-sheet-script.gs). Click the save icon.
4. Click **Deploy → New deployment**. Click the gear next to "Select type" and choose **Web app**.
   - Description: `NOPE forms`
   - Execute as: **Me**
   - Who has access: **Anyone** (this only lets people *send* answers; nobody can read your sheet)
5. Click **Deploy**. Google asks you to authorise: pick your account, then **Advanced → Go to (project name) (unsafe) → Allow**. The warning appears because it's your own script, not a published app.
6. Copy the **Web app URL** (it ends in `/exec`).
7. Paste that URL into `form-config.js` between the quotes on the `NOPE_FORM_ENDPOINT` line, and add the email people can contact you on to `NOPE_CONTACT_EMAIL`.

New answers then appear as rows in two tabs, **Sign-ups** and **Feedback**, created automatically on the first answer.

Tip: add `?ref=instagram` (or any word) to the end of a link you share, and the sheet's `ref` column tells you where each person came from.
