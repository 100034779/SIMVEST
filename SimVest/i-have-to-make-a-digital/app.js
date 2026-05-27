const stockTemplates = [
  { symbol: "TECH", name: "Tech Nova", price: 100, trend: 0.02, risk: 0.12, color: "#2d72d2" },
  { symbol: "FOOD", name: "Snack Planet", price: 45, trend: 0.01, risk: 0.05, color: "#2d965c" },
  { symbol: "GAME", name: "Pixel Forge", price: 70, trend: 0.03, risk: 0.18, color: "#b55729" },
  { symbol: "BANK", name: "Trusty Bank", price: 120, trend: 0.005, risk: 0.04, color: "#5b606a" },
  { symbol: "MOON", name: "Moon Mining", price: 25, trend: 0.04, risk: 0.25, color: "#8e4aa8" },
  { symbol: "ECO", name: "Green Spark", price: 60, trend: 0.015, risk: 0.10, color: "#188488" }
];

let activeUser = "";
let selectedSymbol = "TECH";
let game = createNewGame();

const loginScreen = document.querySelector("#login-screen");
const marketScreen = document.querySelector("#market-screen");
const loginForm = document.querySelector("#login-form");
const createAccountButton = document.querySelector("#create-account");
const loginMessage = document.querySelector("#login-message");
const usernameInput = document.querySelector("#username");
const passwordInput = document.querySelector("#password");
const activeUserLabel = document.querySelector("#active-user");
const logoutButton = document.querySelector("#logout-button");
const dayStat = document.querySelector("#day-stat");
const cashStat = document.querySelector("#cash-stat");
const investedStat = document.querySelector("#invested-stat");
const netWorthStat = document.querySelector("#net-worth-stat");
const marketBody = document.querySelector("#market-body");
const portfolioBody = document.querySelector("#portfolio-body");
const stockSelect = document.querySelector("#stock-select");
const sharesInput = document.querySelector("#shares-input");
const depositInput = document.querySelector("#deposit-input");
const depositButton = document.querySelector("#deposit-button");
const buyButton = document.querySelector("#buy-button");
const sellButton = document.querySelector("#sell-button");
const nextDayButton = document.querySelector("#next-day-button");
const newsLog = document.querySelector("#news-log");
const chartLabel = document.querySelector("#chart-label");
const canvas = document.querySelector("#price-chart");
const ctx = canvas.getContext("2d");

stockTemplates.forEach((stock) => {
  const option = document.createElement("option");
  option.value = stock.symbol;
  option.textContent = `${stock.symbol} - ${stock.name}`;
  stockSelect.appendChild(option);
});

loginForm.addEventListener("submit", (event) => {
  event.preventDefault();
  logIn();
});

createAccountButton.addEventListener("click", createAccount);
logoutButton.addEventListener("click", logOut);
stockSelect.addEventListener("change", () => {
  selectedSymbol = stockSelect.value;
  render();
});
depositButton.addEventListener("click", depositMoney);
buyButton.addEventListener("click", buyShares);
sellButton.addEventListener("click", sellShares);
nextDayButton.addEventListener("click", nextMarketDay);

function createNewGame() {
  return {
    day: 1,
    cash: 0,
    shares: {},
    stocks: stockTemplates.map((stock) => ({
      ...stock,
      latestChange: 0,
      history: [stock.price]
    }))
  };
}

function createAccount() {
  const username = cleanUsername();
  const password = passwordInput.value;
  if (!validateLogin(username, password)) return;

  const users = loadUsers();
  if (users[username]) {
    setLoginMessage("That username already exists. Log in instead.");
    return;
  }

  users[username] = simpleHash(password);
  localStorage.setItem("marketUsers", JSON.stringify(users));
  localStorage.setItem(saveKey(username), JSON.stringify(createNewGame()));
  startSession(username);
}

function logIn() {
  const username = cleanUsername();
  const password = passwordInput.value;
  if (!validateLogin(username, password)) return;

  const users = loadUsers();
  if (!users[username]) {
    setLoginMessage("No account exists for that username.");
    return;
  }
  if (users[username] !== simpleHash(password)) {
    setLoginMessage("That password does not match.");
    return;
  }

  startSession(username);
}

function validateLogin(username, password) {
  if (!/^[A-Za-z0-9_-]{1,24}$/.test(username)) {
    setLoginMessage("Use letters, numbers, underscores, or dashes.");
    return false;
  }
  if (password.length < 3) {
    setLoginMessage("Password must be at least 3 characters.");
    return false;
  }
  return true;
}

function cleanUsername() {
  return usernameInput.value.trim();
}

function loadUsers() {
  return JSON.parse(localStorage.getItem("marketUsers") || "{}");
}

function startSession(username) {
  activeUser = username;
  selectedSymbol = "TECH";
  game = loadGame(username);
  activeUserLabel.textContent = username;
  loginScreen.classList.add("hidden");
  marketScreen.classList.remove("hidden");
  setLoginMessage("");
  render();
}

function logOut() {
  saveGame();
  activeUser = "";
  passwordInput.value = "";
  marketScreen.classList.add("hidden");
  loginScreen.classList.remove("hidden");
}

function loadGame(username) {
  const saved = localStorage.getItem(saveKey(username));
  if (!saved) return createNewGame();
  try {
    return JSON.parse(saved);
  } catch {
    return createNewGame();
  }
}

function saveGame() {
  if (activeUser) {
    localStorage.setItem(saveKey(activeUser), JSON.stringify(game));
  }
}

function saveKey(username) {
  return `marketSave:${username}`;
}

function simpleHash(text) {
  let hash = 0;
  for (let i = 0; i < text.length; i++) {
    hash = ((hash << 5) - hash + text.charCodeAt(i)) | 0;
  }
  return String(hash);
}

function depositMoney() {
  const amount = Number(depositInput.value);
  if (!Number.isFinite(amount) || amount <= 0 || amount > 1000000) {
    setNews("Enter a deposit from $0.01 to $1,000,000.00.");
    return;
  }
  game.cash += amount;
  depositInput.value = "";
  setNews(`Deposited ${formatMoney(amount)}.`);
  saveGame();
  render();
}

function buyShares() {
  const stock = getSelectedStock();
  const shares = getShareCount();
  if (!shares) return;

  const cost = stock.price * shares;
  if (cost > game.cash) {
    setNews(`You need ${formatMoney(cost)}, but only have ${formatMoney(game.cash)}.`);
    return;
  }

  game.cash -= cost;
  game.shares[stock.symbol] = (game.shares[stock.symbol] || 0) + shares;
  setNews(`Bought ${shares} shares of ${stock.symbol} for ${formatMoney(cost)}.`);
  saveGame();
  render();
}

function sellShares() {
  const stock = getSelectedStock();
  const shares = getShareCount();
  if (!shares) return;

  const owned = game.shares[stock.symbol] || 0;
  if (owned < shares) {
    setNews(`You only own ${owned} shares of ${stock.symbol}.`);
    return;
  }

  const value = stock.price * shares;
  game.cash += value;
  game.shares[stock.symbol] = owned - shares;
  if (game.shares[stock.symbol] === 0) {
    delete game.shares[stock.symbol];
  }
  setNews(`Sold ${shares} shares of ${stock.symbol} for ${formatMoney(value)}.`);
  saveGame();
  render();
}

function getShareCount() {
  const shares = Number(sharesInput.value);
  if (!Number.isInteger(shares) || shares < 1) {
    setNews("Enter a whole number of shares.");
    return null;
  }
  return shares;
}

function nextMarketDay() {
  game.day += 1;
  const lines = [`Market day ${game.day}`, ""];

  game.stocks.forEach((stock) => {
    const oldPrice = stock.price;
    const event = advanceStock(stock);
    stock.latestChange = (stock.price - oldPrice) / oldPrice;
    lines.push(`${stock.symbol} moved from ${formatMoney(oldPrice)} to ${formatMoney(stock.price)} (${formatPercent(stock.latestChange)})`);
    if (event) lines.push(`News: ${event}`);
    lines.push("");
  });

  setNews(lines.join("\n"));
  saveGame();
  render();
}

function advanceStock(stock) {
  const randomMove = (Math.random() * 2 - 1) * stock.risk;
  const trendMove = stock.trend * (0.25 + Math.random());
  let totalMove = randomMove + trendMove;
  let event = "";
  const newsRoll = Math.floor(Math.random() * 100);

  if (newsRoll < 7) {
    totalMove += 0.08 + Math.random() * 0.22;
    event = `${stock.name} had excellent news.`;
  } else if (newsRoll < 14) {
    totalMove -= 0.08 + Math.random() * 0.22;
    event = `${stock.name} had bad news.`;
  } else if (newsRoll < 18) {
    totalMove += (Math.random() < 0.5 ? 1 : -1) * (0.25 + Math.random() * 0.35);
    event = `${stock.name} had a wild surprise event.`;
  }

  stock.price = Math.max(1, stock.price * (1 + totalMove));
  stock.history.push(stock.price);
  if (stock.history.length > 40) stock.history.shift();
  return event;
}

function render() {
  stockSelect.value = selectedSymbol;
  dayStat.textContent = game.day;
  cashStat.textContent = formatMoney(game.cash);
  investedStat.textContent = formatMoney(calculateInvestedValue());
  netWorthStat.textContent = formatMoney(game.cash + calculateInvestedValue());
  renderMarket();
  renderPortfolio();
  drawChart(getSelectedStock());
}

function renderMarket() {
  marketBody.innerHTML = "";
  game.stocks.forEach((stock) => {
    const row = document.createElement("tr");
    row.className = stock.symbol === selectedSymbol ? "selected" : "";
    row.innerHTML = `
      <td><strong>${stock.symbol}</strong></td>
      <td>${stock.name}</td>
      <td>${formatMoney(stock.price)}</td>
      <td class="${stock.latestChange >= 0 ? "positive" : "negative"}">${formatPercent(stock.latestChange)}</td>
      <td>${formatPercent(stock.trend)}</td>
      <td>${formatPercent(stock.risk)}</td>
    `;
    row.addEventListener("click", () => {
      selectedSymbol = stock.symbol;
      render();
    });
    marketBody.appendChild(row);
  });
}

function renderPortfolio() {
  portfolioBody.innerHTML = "";
  let hasRows = false;
  game.stocks.forEach((stock) => {
    const shares = game.shares[stock.symbol] || 0;
    if (shares > 0) {
      hasRows = true;
      const row = document.createElement("tr");
      row.innerHTML = `
        <td><strong>${stock.symbol}</strong></td>
        <td>${stock.name}</td>
        <td>${shares}</td>
        <td>${formatMoney(stock.price)}</td>
        <td>${formatMoney(stock.price * shares)}</td>
      `;
      portfolioBody.appendChild(row);
    }
  });

  if (!hasRows) {
    const row = document.createElement("tr");
    row.innerHTML = `<td colspan="5">You do not own any shares yet.</td>`;
    portfolioBody.appendChild(row);
  }
}

function drawChart(stock) {
  chartLabel.textContent = stock.symbol;
  ctx.clearRect(0, 0, canvas.width, canvas.height);

  const left = 70;
  const top = 34;
  const right = canvas.width - 24;
  const bottom = canvas.height - 48;
  const values = stock.history;
  let min = Math.min(...values);
  let max = Math.max(...values);
  const padding = Math.max(1, (max - min) * 0.15);
  min -= padding;
  max += padding;

  ctx.fillStyle = "#fbfcfe";
  ctx.fillRect(left, top, right - left, bottom - top);
  ctx.strokeStyle = "#dce3ec";
  ctx.strokeRect(left, top, right - left, bottom - top);

  ctx.font = "12px Arial";
  ctx.fillStyle = "#697386";
  for (let i = 0; i <= 4; i++) {
    const y = top + ((bottom - top) * i) / 4;
    const labelValue = max - ((max - min) * i) / 4;
    ctx.strokeStyle = "#e4eaf1";
    ctx.beginPath();
    ctx.moveTo(left, y);
    ctx.lineTo(right, y);
    ctx.stroke();
    ctx.fillText(formatMoney(labelValue), 8, y + 4);
  }

  ctx.strokeStyle = stock.color;
  ctx.lineWidth = 5;
  ctx.lineCap = "round";
  ctx.lineJoin = "round";
  ctx.beginPath();
  values.forEach((value, index) => {
    const x = values.length === 1 ? left : left + (index * (right - left)) / (values.length - 1);
    const y = bottom - ((value - min) * (bottom - top)) / (max - min);
    if (index === 0) ctx.moveTo(x, y);
    else ctx.lineTo(x, y);
  });
  ctx.stroke();

  const current = values[values.length - 1];
  const dotX = values.length === 1 ? left : right;
  const dotY = bottom - ((current - min) * (bottom - top)) / (max - min);
  ctx.fillStyle = "#ffffff";
  ctx.beginPath();
  ctx.arc(dotX, dotY, 8, 0, Math.PI * 2);
  ctx.fill();
  ctx.strokeStyle = stock.color;
  ctx.lineWidth = 3;
  ctx.stroke();

  ctx.fillStyle = "#18212f";
  ctx.font = "bold 15px Arial";
  ctx.fillText(`${stock.symbol} ${stock.name}`, left, 22);
  ctx.fillText(`Current: ${formatMoney(current)}`, left, canvas.height - 16);
  ctx.fillText(`Change: ${formatPercent(stock.latestChange)}`, right - 116, 22);
}

function getSelectedStock() {
  return game.stocks.find((stock) => stock.symbol === selectedSymbol) || game.stocks[0];
}

function calculateInvestedValue() {
  return game.stocks.reduce((total, stock) => total + (game.shares[stock.symbol] || 0) * stock.price, 0);
}

function formatMoney(value) {
  return value.toLocaleString("en-US", { style: "currency", currency: "USD" });
}

function formatPercent(value) {
  return `${(value * 100).toFixed(2)}%`;
}

function setNews(text) {
  newsLog.textContent = text;
}

function setLoginMessage(text) {
  loginMessage.textContent = text;
}
