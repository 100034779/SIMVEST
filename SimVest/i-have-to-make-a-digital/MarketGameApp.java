import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Random;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingConstants;
import javax.swing.UIManager;
import javax.swing.table.DefaultTableModel;

public class MarketGameApp {
    private static final String USER_FILE = "market_users.txt";
    private static final DecimalFormat MONEY = new DecimalFormat("$0.00");
    private static final Random RANDOM = new Random();

    private final LinkedHashMap<String, FakeStock> stocks = new LinkedHashMap<>();
    private Player player = new Player();
    private String currentUser;
    private int day = 1;

    private JFrame frame;
    private JLabel dayLabel;
    private JLabel cashLabel;
    private JLabel investedLabel;
    private JLabel netWorthLabel;
    private DefaultTableModel marketModel;
    private DefaultTableModel portfolioModel;
    private JComboBox<String> stockPicker;
    private ChartPanel chartPanel;
    private JTextArea newsArea;

    public void start() {
        setLookAndFeel();
        createStocks();
        if (!showLoginScreen()) {
            return;
        }
        loadGame();
        buildWindow();
        refreshScreen();
    }

    private void setLookAndFeel() {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) {
            // Default Swing look is fine.
        }
    }

    private void createStocks() {
        stocks.put("TECH", new FakeStock("TECH", "Tech Nova", 100.00, 0.02, 0.12, new Color(45, 114, 210)));
        stocks.put("FOOD", new FakeStock("FOOD", "Snack Planet", 45.00, 0.01, 0.05, new Color(45, 150, 92)));
        stocks.put("GAME", new FakeStock("GAME", "Pixel Forge", 70.00, 0.03, 0.18, new Color(181, 87, 41)));
        stocks.put("BANK", new FakeStock("BANK", "Trusty Bank", 120.00, 0.005, 0.04, new Color(91, 96, 106)));
        stocks.put("MOON", new FakeStock("MOON", "Moon Mining", 25.00, 0.04, 0.25, new Color(142, 74, 168)));
        stocks.put("ECO", new FakeStock("ECO", "Green Spark", 60.00, 0.015, 0.10, new Color(24, 132, 136)));
    }

    private boolean showLoginScreen() {
        while (true) {
            JTextField usernameField = new JTextField(18);
            JPasswordField passwordField = new JPasswordField(18);

            JPanel form = new JPanel(new GridBagLayout());
            GridBagConstraints gbc = new GridBagConstraints();
            gbc.insets = new Insets(6, 6, 6, 6);
            gbc.fill = GridBagConstraints.HORIZONTAL;

            addLoginRow(form, gbc, 0, "Username", usernameField);
            addLoginRow(form, gbc, 1, "Password", passwordField);

            JTextArea note = new JTextArea("Use Log In for an existing account, or Create Account for a new one. Do not use a real password.");
            note.setEditable(false);
            note.setOpaque(false);
            note.setLineWrap(true);
            note.setWrapStyleWord(true);
            gbc.gridx = 0;
            gbc.gridy = 2;
            gbc.gridwidth = 2;
            form.add(note, gbc);

            Object[] options = {"Log In", "Create Account", "Exit"};
            int choice = JOptionPane.showOptionDialog(null, form, "Market Login",
                    JOptionPane.DEFAULT_OPTION, JOptionPane.PLAIN_MESSAGE, null, options, options[0]);

            if (choice == 2 || choice == JOptionPane.CLOSED_OPTION) {
                return false;
            }

            String username = usernameField.getText().trim();
            String password = new String(passwordField.getPassword());
            if (!username.matches("[A-Za-z0-9_-]{1,24}")) {
                showDialogError("Username can only use letters, numbers, underscores, or dashes.");
                continue;
            }
            if (password.length() < 3) {
                showDialogError("Password must be at least 3 characters.");
                continue;
            }

            boolean success = choice == 0 ? logIn(username, password) : createAccount(username, password);
            if (success) {
                currentUser = username;
                return true;
            }
        }
    }

    private void addLoginRow(JPanel form, GridBagConstraints gbc, int row, String label, java.awt.Component input) {
        gbc.gridx = 0;
        gbc.gridy = row;
        gbc.gridwidth = 1;
        form.add(new JLabel(label), gbc);
        gbc.gridx = 1;
        form.add(input, gbc);
    }

    private boolean logIn(String username, String password) {
        String savedHash = findSavedPasswordHash(username);
        if (savedHash == null) {
            showDialogError("No account exists for that username. Create an account first.");
            return false;
        }
        if (!savedHash.equals(hashPassword(password))) {
            showDialogError("That password does not match.");
            return false;
        }
        return true;
    }

    private boolean createAccount(String username, String password) {
        if (findSavedPasswordHash(username) != null) {
            showDialogError("That username already exists. Log in instead.");
            return false;
        }
        try (BufferedWriter writer = new BufferedWriter(new FileWriter(USER_FILE, true))) {
            writer.write(username + "," + hashPassword(password));
            writer.newLine();
            return true;
        } catch (IOException error) {
            showDialogError("Could not create account: " + error.getMessage());
            return false;
        }
    }

    private String findSavedPasswordHash(String username) {
        File file = new File(USER_FILE);
        if (!file.exists()) {
            return null;
        }
        try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
            String line;
            while ((line = reader.readLine()) != null) {
                String[] parts = line.split(",", 2);
                if (parts.length == 2 && parts[0].equals(username)) {
                    return parts[1];
                }
            }
        } catch (IOException ignored) {
            return null;
        }
        return null;
    }

    private String hashPassword(String password) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] bytes = digest.digest(password.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder();
            for (byte value : bytes) {
                hex.append(String.format("%02x", value));
            }
            return hex.toString();
        } catch (NoSuchAlgorithmException error) {
            throw new IllegalStateException("SHA-256 is required.", error);
        }
    }

    private void buildWindow() {
        frame = new JFrame("Non-Money Finance Market");
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setMinimumSize(new Dimension(1000, 700));
        frame.setLayout(new BorderLayout());
        frame.add(buildHeader(), BorderLayout.NORTH);
        frame.add(buildTabs(), BorderLayout.CENTER);
        frame.pack();
        frame.setLocationRelativeTo(null);
        frame.setVisible(true);
    }

    private JPanel buildHeader() {
        JPanel header = new JPanel(new BorderLayout(16, 8));
        header.setBorder(BorderFactory.createEmptyBorder(16, 18, 14, 18));
        header.setBackground(new Color(245, 247, 250));

        JLabel title = new JLabel("Non-Money Finance Market");
        title.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 26));
        JLabel subtitle = new JLabel("Signed in as " + currentUser + ". No real money is used.");
        subtitle.setForeground(new Color(89, 96, 105));

        JPanel titlePanel = new JPanel(new GridLayout(2, 1));
        titlePanel.setOpaque(false);
        titlePanel.add(title);
        titlePanel.add(subtitle);

        JPanel summary = new JPanel(new GridLayout(1, 4, 10, 0));
        summary.setOpaque(false);
        dayLabel = buildSummaryLabel();
        cashLabel = buildSummaryLabel();
        investedLabel = buildSummaryLabel();
        netWorthLabel = buildSummaryLabel();
        summary.add(dayLabel);
        summary.add(cashLabel);
        summary.add(investedLabel);
        summary.add(netWorthLabel);

        header.add(titlePanel, BorderLayout.WEST);
        header.add(summary, BorderLayout.CENTER);
        return header;
    }

    private JLabel buildSummaryLabel() {
        JLabel label = new JLabel("", SwingConstants.CENTER);
        label.setOpaque(true);
        label.setBackground(Color.WHITE);
        label.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(220, 225, 232)),
                BorderFactory.createEmptyBorder(10, 12, 10, 12)));
        return label;
    }

    private JTabbedPane buildTabs() {
        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("Market", buildMarketPanel());
        tabs.addTab("Portfolio", buildPortfolioPanel());
        tabs.addTab("Tutorial", buildTutorialPanel());
        return tabs;
    }

    private JPanel buildMarketPanel() {
        JPanel panel = new JPanel(new BorderLayout(14, 14));
        panel.setBorder(BorderFactory.createEmptyBorder(16, 18, 18, 18));

        marketModel = new DefaultTableModel(new Object[]{"Symbol", "Name", "Price", "Change", "Trend", "Risk"}, 0) {
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        JTable marketTable = new JTable(marketModel);
        marketTable.setRowHeight(28);
        marketTable.setSelectionMode(0);
        marketTable.getSelectionModel().addListSelectionListener(event -> {
            int row = marketTable.getSelectedRow();
            if (!event.getValueIsAdjusting() && row >= 0) {
                String symbol = String.valueOf(marketModel.getValueAt(row, 0));
                stockPicker.setSelectedItem(symbol);
                chartPanel.setStock(stocks.get(symbol));
            }
        });

        JPanel controls = new JPanel(new GridBagLayout());
        controls.setBorder(BorderFactory.createTitledBorder("Actions"));
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(6, 6, 6, 6);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        stockPicker = new JComboBox<>(stocks.keySet().toArray(new String[0]));
        JSpinner shareSpinner = new JSpinner(new SpinnerNumberModel(1, 1, 100000, 1));
        chartPanel = new ChartPanel();
        chartPanel.setPreferredSize(new Dimension(460, 380));
        stockPicker.addActionListener(event -> chartPanel.setStock(stocks.get((String) stockPicker.getSelectedItem())));

        addControl(controls, gbc, 0, "Stock", stockPicker);
        addControl(controls, gbc, 1, "Shares", shareSpinner);
        addButton(controls, gbc, 2, "Deposit", event -> depositMoney());
        addButton(controls, gbc, 3, "Buy Shares", event -> buyStock((String) stockPicker.getSelectedItem(), (Integer) shareSpinner.getValue()));
        addButton(controls, gbc, 4, "Sell Shares", event -> sellStock((String) stockPicker.getSelectedItem(), (Integer) shareSpinner.getValue()));
        addButton(controls, gbc, 5, "Next Market Day", event -> nextMarketDay());
        addButton(controls, gbc, 6, "Save", event -> {
            saveGame();
            showMessage("Saved your finance file.");
        });

        newsArea = new JTextArea("Welcome. Deposit fake money, buy shares, then press Next Market Day.");
        newsArea.setEditable(false);
        newsArea.setLineWrap(true);
        newsArea.setWrapStyleWord(true);
        newsArea.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        JPanel rightPanel = new JPanel(new BorderLayout(12, 12));
        rightPanel.add(controls, BorderLayout.NORTH);
        rightPanel.add(chartPanel, BorderLayout.CENTER);
        rightPanel.add(new JScrollPane(newsArea), BorderLayout.SOUTH);

        panel.add(new JScrollPane(marketTable), BorderLayout.CENTER);
        panel.add(rightPanel, BorderLayout.EAST);
        return panel;
    }

    private void addControl(JPanel panel, GridBagConstraints gbc, int row, String label, java.awt.Component component) {
        gbc.gridx = 0;
        gbc.gridy = row;
        gbc.gridwidth = 1;
        gbc.weightx = 0;
        panel.add(new JLabel(label), gbc);
        gbc.gridx = 1;
        gbc.weightx = 1;
        panel.add(component, gbc);
    }

    private void addButton(JPanel panel, GridBagConstraints gbc, int row, String text, java.awt.event.ActionListener action) {
        JButton button = new JButton(text);
        button.addActionListener(action);
        gbc.gridx = 0;
        gbc.gridy = row;
        gbc.gridwidth = 2;
        gbc.weightx = 1;
        panel.add(button, gbc);
    }

    private JPanel buildPortfolioPanel() {
        JPanel panel = new JPanel(new BorderLayout(14, 14));
        panel.setBorder(BorderFactory.createEmptyBorder(16, 18, 18, 18));
        portfolioModel = new DefaultTableModel(new Object[]{"Symbol", "Name", "Shares", "Price", "Value"}, 0) {
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        JTable portfolioTable = new JTable(portfolioModel);
        portfolioTable.setRowHeight(28);
        panel.add(new JScrollPane(portfolioTable), BorderLayout.CENTER);
        return panel;
    }

    private JPanel buildTutorialPanel() {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setBorder(BorderFactory.createEmptyBorder(20, 24, 20, 24));
        JTextArea tutorial = new JTextArea("""
                How to play

                1. Create an account or log in.
                2. Press Deposit to add fake money.
                3. Pick a fake stock from the Stock menu.
                4. Choose how many shares you want.
                5. Press Buy Shares to invest.
                6. Press Next Market Day to make every stock move randomly.
                7. Press Sell Shares when you want cash back.
                8. Press Save to keep your progress.

                Trend means the stock's usual direction.
                Risk means how wild the random changes can be.
                Change shows what happened on the latest market day.

                This is a local project login, not real banking security.
                """);
        tutorial.setEditable(false);
        tutorial.setLineWrap(true);
        tutorial.setWrapStyleWord(true);
        tutorial.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 16));
        panel.add(tutorial, BorderLayout.CENTER);
        return panel;
    }

    private void depositMoney() {
        String input = JOptionPane.showInputDialog(frame, "Fake money to deposit:", "Deposit", JOptionPane.PLAIN_MESSAGE);
        if (input == null) {
            return;
        }
        try {
            double amount = Double.parseDouble(input.trim());
            if (amount <= 0 || amount > 1_000_000) {
                showError("Enter an amount from $0.01 to $1,000,000.00.");
                return;
            }
            player.cash += amount;
            newsArea.setText("Deposited " + MONEY.format(amount) + ".");
            saveGame();
            refreshScreen();
        } catch (NumberFormatException error) {
            showError("Please enter a valid number.");
        }
    }

    private void buyStock(String symbol, int shares) {
        FakeStock stock = stocks.get(symbol);
        double cost = shares * stock.price;
        if (cost > player.cash) {
            showError("You need " + MONEY.format(cost) + ", but only have " + MONEY.format(player.cash) + ".");
            return;
        }
        player.cash -= cost;
        player.shares.put(symbol, player.shares.getOrDefault(symbol, 0) + shares);
        newsArea.setText("Bought " + shares + " shares of " + symbol + " for " + MONEY.format(cost) + ".");
        saveGame();
        refreshScreen();
    }

    private void sellStock(String symbol, int shares) {
        FakeStock stock = stocks.get(symbol);
        int owned = player.shares.getOrDefault(symbol, 0);
        if (owned < shares) {
            showError("You only own " + owned + " shares of " + symbol + ".");
            return;
        }
        double value = shares * stock.price;
        player.cash += value;
        int remaining = owned - shares;
        if (remaining == 0) {
            player.shares.remove(symbol);
        } else {
            player.shares.put(symbol, remaining);
        }
        newsArea.setText("Sold " + shares + " shares of " + symbol + " for " + MONEY.format(value) + ".");
        saveGame();
        refreshScreen();
    }

    private void nextMarketDay() {
        day++;
        StringBuilder news = new StringBuilder("Market day ").append(day).append("\n\n");
        for (FakeStock stock : stocks.values()) {
            double oldPrice = stock.price;
            String event = stock.advanceDay();
            stock.latestChange = (stock.price - oldPrice) / oldPrice;
            news.append(stock.symbol).append(" moved from ").append(MONEY.format(oldPrice))
                    .append(" to ").append(MONEY.format(stock.price))
                    .append(" (").append(percent(stock.latestChange)).append(")\n");
            if (!event.isEmpty()) {
                news.append("News: ").append(event).append("\n");
            }
            news.append("\n");
        }
        newsArea.setText(news.toString());
        saveGame();
        refreshScreen();
    }

    private void refreshScreen() {
        dayLabel.setText("<html><b>Day</b><br>" + day + "</html>");
        cashLabel.setText("<html><b>Cash</b><br>" + MONEY.format(player.cash) + "</html>");
        investedLabel.setText("<html><b>Invested</b><br>" + MONEY.format(calculateInvestedValue()) + "</html>");
        netWorthLabel.setText("<html><b>Net Worth</b><br>" + MONEY.format(calculateNetWorth()) + "</html>");

        marketModel.setRowCount(0);
        for (FakeStock stock : stocks.values()) {
            marketModel.addRow(new Object[]{stock.symbol, stock.name, MONEY.format(stock.price),
                    percent(stock.latestChange), percent(stock.trend), percent(stock.risk)});
        }

        portfolioModel.setRowCount(0);
        for (FakeStock stock : stocks.values()) {
            int shares = player.shares.getOrDefault(stock.symbol, 0);
            if (shares > 0) {
                portfolioModel.addRow(new Object[]{stock.symbol, stock.name, shares,
                        MONEY.format(stock.price), MONEY.format(shares * stock.price)});
            }
        }

        if (stockPicker.getSelectedItem() == null) {
            stockPicker.setSelectedIndex(0);
        }
        chartPanel.setStock(stocks.get((String) stockPicker.getSelectedItem()));
    }

    private double calculateInvestedValue() {
        double total = 0.0;
        for (FakeStock stock : stocks.values()) {
            total += player.shares.getOrDefault(stock.symbol, 0) * stock.price;
        }
        return total;
    }

    private double calculateNetWorth() {
        return player.cash + calculateInvestedValue();
    }

    private String percent(double value) {
        return String.format("%.2f%%", value * 100);
    }

    private void showMessage(String message) {
        JOptionPane.showMessageDialog(frame, message, "Market Game", JOptionPane.INFORMATION_MESSAGE);
    }

    private void showError(String message) {
        JOptionPane.showMessageDialog(frame, message, "Check that again", JOptionPane.ERROR_MESSAGE);
    }

    private void showDialogError(String message) {
        JOptionPane.showMessageDialog(null, message, "Market Game", JOptionPane.ERROR_MESSAGE);
    }

    private void saveGame() {
        try (BufferedWriter writer = new BufferedWriter(new FileWriter(saveFileForCurrentUser()))) {
            writer.write("day=" + day);
            writer.newLine();
            writer.write("cash=" + player.cash);
            writer.newLine();
            for (FakeStock stock : stocks.values()) {
                writer.write("stock=" + stock.symbol + "," + stock.price + "," + stock.latestChange);
                writer.newLine();
            }
            for (Map.Entry<String, Integer> entry : player.shares.entrySet()) {
                writer.write("shares=" + entry.getKey() + "," + entry.getValue());
                writer.newLine();
            }
        } catch (IOException error) {
            showError("Could not save game: " + error.getMessage());
        }
    }

    private void loadGame() {
        player = new Player();
        File file = saveFileForCurrentUser();
        if (!file.exists()) {
            return;
        }
        try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.startsWith("day=")) {
                    day = Integer.parseInt(line.substring(4));
                } else if (line.startsWith("cash=")) {
                    player.cash = Double.parseDouble(line.substring(5));
                } else if (line.startsWith("stock=")) {
                    loadStockLine(line);
                } else if (line.startsWith("shares=")) {
                    String[] parts = line.substring(7).split(",");
                    if (parts.length == 2 && stocks.containsKey(parts[0])) {
                        player.shares.put(parts[0], Integer.parseInt(parts[1]));
                    }
                }
            }
        } catch (IOException | NumberFormatException error) {
            player = new Player();
            day = 1;
        }
    }

    private void loadStockLine(String line) {
        String[] parts = line.substring(6).split(",");
        if (parts.length >= 2 && stocks.containsKey(parts[0])) {
            FakeStock stock = stocks.get(parts[0]);
            stock.price = Double.parseDouble(parts[1]);
            if (parts.length >= 3) {
                stock.latestChange = Double.parseDouble(parts[2]);
            }
            stock.history.clear();
            stock.history.add(stock.price);
        }
    }

    private File saveFileForCurrentUser() {
        return new File("finance_save_" + currentUser + ".txt");
    }

    private static class Player {
        private double cash = 0.0;
        private final LinkedHashMap<String, Integer> shares = new LinkedHashMap<>();
    }

    private static class FakeStock {
        private final String symbol;
        private final String name;
        private final double trend;
        private final double risk;
        private final Color color;
        private final ArrayList<Double> history = new ArrayList<>();
        private double price;
        private double latestChange = 0.0;

        private FakeStock(String symbol, String name, double price, double trend, double risk, Color color) {
            this.symbol = symbol;
            this.name = name;
            this.price = price;
            this.trend = trend;
            this.risk = risk;
            this.color = color;
            this.history.add(price);
        }

        private String advanceDay() {
            double randomMove = (RANDOM.nextDouble() * 2 - 1) * risk;
            double trendMove = trend * (0.25 + RANDOM.nextDouble());
            double totalMove = randomMove + trendMove;
            String event = "";

            int newsRoll = RANDOM.nextInt(100);
            if (newsRoll < 7) {
                totalMove += 0.08 + RANDOM.nextDouble() * 0.22;
                event = name + " had excellent news.";
            } else if (newsRoll < 14) {
                totalMove -= 0.08 + RANDOM.nextDouble() * 0.22;
                event = name + " had bad news.";
            } else if (newsRoll < 18) {
                totalMove += (RANDOM.nextBoolean() ? 1 : -1) * (0.25 + RANDOM.nextDouble() * 0.35);
                event = name + " had a wild surprise event.";
            }

            price *= 1 + totalMove;
            if (price < 1.00) {
                price = 1.00;
            }
            history.add(price);
            if (history.size() > 40) {
                history.remove(0);
            }
            return event;
        }
    }

    private static class ChartPanel extends JPanel {
        private FakeStock stock;

        private ChartPanel() {
            setBorder(BorderFactory.createTitledBorder("Price Chart"));
            setBackground(Color.WHITE);
        }

        private void setStock(FakeStock stock) {
            this.stock = stock;
            repaint();
        }

        protected void paintComponent(Graphics graphics) {
            super.paintComponent(graphics);
            Graphics2D g = (Graphics2D) graphics;
            g.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING, java.awt.RenderingHints.VALUE_ANTIALIAS_ON);

            int left = 76;
            int top = 54;
            int right = getWidth() - 32;
            int bottom = getHeight() - 58;

            g.setColor(new Color(248, 250, 252));
            g.fillRect(left, top, right - left, bottom - top);
            g.setColor(new Color(218, 225, 233));
            g.drawRect(left, top, right - left, bottom - top);

            if (stock == null || stock.history.isEmpty()) {
                return;
            }

            double min = stock.history.get(0);
            double max = stock.history.get(0);
            for (double price : stock.history) {
                min = Math.min(min, price);
                max = Math.max(max, price);
            }
            double padding = Math.max(1.0, (max - min) * 0.15);
            min -= padding;
            max += padding;

            g.setColor(new Color(58, 63, 71));
            g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 16));
            g.drawString(stock.symbol + " " + stock.name, left, 28);

            g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
            for (int i = 0; i <= 4; i++) {
                int y = top + (bottom - top) * i / 4;
                double labelValue = max - (max - min) * i / 4;
                g.setColor(new Color(224, 230, 237));
                g.drawLine(left, y, right, y);
                g.setColor(new Color(87, 96, 108));
                g.drawString(MONEY.format(labelValue), 8, y + 4);
            }

            int size = stock.history.size();
            g.setStroke(new BasicStroke(4.0f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.setColor(stock.color);
            for (int i = 1; i < size; i++) {
                int x1 = left + (int) ((i - 1) * (right - left) / Math.max(1.0, size - 1.0));
                int x2 = left + (int) (i * (right - left) / Math.max(1.0, size - 1.0));
                int y1 = bottom - (int) ((stock.history.get(i - 1) - min) * (bottom - top) / (max - min));
                int y2 = bottom - (int) ((stock.history.get(i) - min) * (bottom - top) / (max - min));
                g.drawLine(x1, y1, x2, y2);
            }

            double current = stock.history.get(size - 1);
            int dotX = size == 1 ? left : right;
            int dotY = bottom - (int) ((current - min) * (bottom - top) / (max - min));
            g.setStroke(new BasicStroke(3.0f));
            g.setColor(Color.WHITE);
            g.fillOval(dotX - 8, dotY - 8, 16, 16);
            g.setColor(stock.color);
            g.drawOval(dotX - 8, dotY - 8, 16, 16);

            g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 13));
            g.drawString("Current: " + MONEY.format(current), left, getHeight() - 18);
            g.drawString("Change: " + String.format("%.2f%%", stock.latestChange * 100), right - 116, 28);
        }
    }
}
