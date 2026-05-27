# Non-Money Finance Market

This project now has a website version and a Java Swing version. The website version is the easiest one to open and share.

## Website Version

Open this file in a browser:

```text
index.html
```

Website files:

- `index.html`
- `styles.css`
- `app.js`

The website saves accounts and game progress in the browser using `localStorage`.

## Java Version

Compile and run:

```bash
javac MarketGame.java MarketGameApp.java
java MarketGame
```

## Features

- Fake money deposits
- Username and password startup screen
- Six different fake stocks
- Random market price changes
- Surprise news events
- Buying and selling shares
- Visual market table
- Portfolio and net worth screen
- Larger price chart for the selected stock
- Tutorial tab
- Automatic saving for each user

## Saving

Website:

- Uses browser `localStorage`.
- Progress stays in that browser on that computer.

Java:

- `market_users.txt` stores usernames and hashed passwords.
- `finance_save_USERNAME.txt` stores each user's game progress.

This is a simple local login for a class project. Do not use a real password.

No real money is involved.
