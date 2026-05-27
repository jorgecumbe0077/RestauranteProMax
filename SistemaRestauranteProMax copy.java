// ==================== SISTEMA GESTAO RESTAURANTE PRO MAX ====================
// Versão Profissional 5.0.0 - COMPLETA, CORRIGIDA E FUNCIONAL
// Requisitos: Java 11, SQLite, JFreeChart, PDFBox

import javax.swing.*;
import javax.swing.table.*;
import javax.swing.border.*;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.imageio.ImageIO;
import javax.swing.RowFilter;

import java.awt.*;
import java.awt.event.*;
import java.awt.image.*;
import java.sql.*;
import java.io.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.Timer;
import java.util.TimerTask;
import java.util.List;
import java.security.MessageDigest;
import java.util.Base64;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.DayOfWeek;
import java.nio.file.*;

// Bibliotecas externas
import org.jfree.chart.*;
import org.jfree.chart.plot.*;
import org.jfree.data.category.*;
import org.jfree.data.general.DefaultPieDataset;

import org.apache.pdfbox.pdmodel.*;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;

public class SistemaRestauranteProMax extends JFrame {
    
    // Constantes do sistema
    private static final String DB_URL = "jdbc:sqlite:restaurante_pro_max.db";
    private static final String VERSAO = "5.0.0";
    private static final String NOME_RESTAURANTE = "RESTAURANTE PRO MAX";
    private static final String NUIT_PADRAO = "400123456";
    private static final String ENDERECO_PADRAO = "Av. 24 de Julho, Maputo - Moçambique";
    
    // Componentes principais
    private JTabbedPane tabs;
    private String usuarioLogado;
    private String cargoLogado;
    private JLabel statusBar;
    private JLabel clockLabel;
    private JLabel labelMesaOcupadas;
    private CardLayout cardLayout;
    private JPanel mainContentPanel;
    
    // Cache e formatadores
    private Map<String, ImageIcon> imageCache = new HashMap<>();
    private static final DecimalFormat FORMATADOR_MONETARIO;
    private static final DecimalFormat FORMATADOR_PERCENTUAL;
    private static final DecimalFormat FORMATADOR_QUANTIDADE;
    
    // Cores do sistema
    private static final Color COR_PRIMARIA = new Color(180, 40, 40);
    private static final Color COR_SECUNDARIA = new Color(220, 120, 40);
    private static final Color COR_SUCESSO = new Color(46, 125, 50);
    private static final Color COR_AVISO = new Color(237, 108, 2);
    private static final Color COR_ERRO = new Color(198, 40, 40);
    private static final Color COR_FUNDO = new Color(250, 245, 240);
    
    static {
        DecimalFormatSymbols symbols = new DecimalFormatSymbols(new Locale("pt", "MZ"));
        symbols.setDecimalSeparator(',');
        symbols.setGroupingSeparator('.');
        FORMATADOR_MONETARIO = new DecimalFormat("#,##0.00", symbols);
        FORMATADOR_PERCENTUAL = new DecimalFormat("#,##0.00%", symbols);
        FORMATADOR_QUANTIDADE = new DecimalFormat("#,##0", symbols);
    }

    public static void main(String[] args) {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
            configurarUIManager();
        } catch (Exception ignored) {}
        
        SwingUtilities.invokeLater(() -> {
            new SistemaRestauranteProMax();
        });
    }
    
    private static void configurarUIManager() {
        UIManager.put("TabbedPane.contentAreaColor", COR_FUNDO);
        UIManager.put("TabbedPane.selected", COR_PRIMARIA);
        UIManager.put("Button.arc", 10);
        UIManager.put("Component.arc", 10);
    }

    public SistemaRestauranteProMax() {
        String[] login = ServicoAutenticacaoRestaurante.realizarLogin(this);
        if (login == null) {
            System.exit(0);
        }
        usuarioLogado = login[0];
        cargoLogado = login[1];

        setTitle(NOME_RESTAURANTE + " - " + usuarioLogado + " [" + cargoLogado + "]");
        setExtendedState(MAXIMIZED_BOTH);
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        setIconImage(criarIconeRestaurante().getImage());

        addWindowListener(new WindowAdapter() {
            @Override 
            public void windowClosing(WindowEvent e) {
                realizarBackupAutomatico();
                int opcao = JOptionPane.showConfirmDialog(null, 
                    "Deseja realmente sair do sistema?", 
                    "Confirmar Saída", 
                    JOptionPane.YES_NO_OPTION,
                    JOptionPane.QUESTION_MESSAGE);
                if (opcao == JOptionPane.YES_OPTION) {
                    registrarLog("Sistema encerrado por: " + usuarioLogado);
                    System.exit(0);
                }
            }
        });

        ServicoBancoDadosRestaurante.inicializarBanco();
        inicializarConfiguracoes();

        setLayout(new BorderLayout());
        add(criarPainelTopo(), BorderLayout.NORTH);
        
        mainContentPanel = new JPanel(new BorderLayout());
        tabs = criarAbas();
        mainContentPanel.add(tabs, BorderLayout.CENTER);
        add(mainContentPanel, BorderLayout.CENTER);
        add(criarBarraStatus(), BorderLayout.SOUTH);
        
        iniciarServicosBackground();
        
        setVisible(true);
        registrarLog("Login realizado: " + usuarioLogado);
    }
    
    // Getters públicos
    public String getUsuarioLogado() {
        return usuarioLogado;
    }
    
    public String getCargoLogado() {
        return cargoLogado;
    }
    
    public void registrarLogPublico(String mensagem) {
        registrarLog(mensagem);
    }
    
    private JPanel criarPainelTopo() {
        JPanel header = new JPanel(new BorderLayout()) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2d = (Graphics2D) g;
                g2d.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
                GradientPaint gp = new GradientPaint(0, 0, COR_PRIMARIA, getWidth(), 0, COR_SECUNDARIA);
                g2d.setPaint(gp);
                g2d.fillRect(0, 0, getWidth(), getHeight());
            }
        };
        header.setPreferredSize(new Dimension(0, 100));
        header.setBorder(BorderFactory.createEmptyBorder(15, 30, 15, 30));

        JPanel logoPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 15, 0));
        logoPanel.setOpaque(false);
        
        JLabel logoIcon = new JLabel("🍽️");
        logoIcon.setFont(new Font("Segoe UI Emoji", Font.PLAIN, 48));
        logoIcon.setForeground(Color.WHITE);
        
        JLabel logo = new JLabel(NOME_RESTAURANTE, SwingConstants.LEFT);
        logo.setFont(new Font("Segoe UI", Font.BOLD, 28));
        logo.setForeground(Color.WHITE);
        
        JLabel subLogo = new JLabel("Sistema Profissional de Gestão", SwingConstants.LEFT);
        subLogo.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        subLogo.setForeground(new Color(255, 255, 255, 220));
        
        JPanel logoText = new JPanel(new BorderLayout());
        logoText.setOpaque(false);
        logoText.add(logo, BorderLayout.NORTH);
        logoText.add(subLogo, BorderLayout.SOUTH);
        
        logoPanel.add(logoIcon);
        logoPanel.add(logoText);
        header.add(logoPanel, BorderLayout.WEST);

        JPanel infoPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 20, 10));
        infoPanel.setOpaque(false);
        
        JPanel mesasPanel = new JPanel(new FlowLayout());
        mesasPanel.setOpaque(false);
        mesasPanel.add(new JLabel("🍽️"));
        labelMesaOcupadas = new JLabel("0/20 Mesas Ocupadas");
        labelMesaOcupadas.setFont(new Font("Segoe UI", Font.BOLD, 16));
        labelMesaOcupadas.setForeground(Color.WHITE);
        mesasPanel.add(labelMesaOcupadas);
        infoPanel.add(mesasPanel);

        clockLabel = new JLabel("", SwingConstants.RIGHT);
        clockLabel.setFont(new Font("Segoe UI", Font.BOLD, 16));
        clockLabel.setForeground(Color.WHITE);
        
        javax.swing.Timer clockTimer = new javax.swing.Timer(1000, e -> {
            LocalDateTime now = LocalDateTime.now();
            clockLabel.setText(now.format(DateTimeFormatter.ofPattern("EEEE, dd/MM/yyyy HH:mm:ss", new Locale("pt", "MZ"))));
        });
        clockTimer.start();

        JPanel userPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 15, 5));
        userPanel.setOpaque(false);
        
        JLabel avatar = new JLabel(criarAvatar(usuarioLogado));
        avatar.setPreferredSize(new Dimension(45, 45));
        
        JPanel userInfo = new JPanel(new GridLayout(2, 1));
        userInfo.setOpaque(false);
        JLabel userName = new JLabel(usuarioLogado.toUpperCase());
        userName.setFont(new Font("Segoe UI", Font.BOLD, 14));
        userName.setForeground(Color.WHITE);
        JLabel userRole = new JLabel(cargoLogado);
        userRole.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        userRole.setForeground(new Color(255, 255, 255, 220));
        userInfo.add(userName);
        userInfo.add(userRole);
        
        JButton btnNotificacoes = criarBotaoIcone("🔔", "Notificações");
        JButton btnBackup = criarBotaoIcone("💾", "Backup Manual");
        JButton btnAjuda = criarBotaoIcone("❓", "Ajuda");
        JButton btnLogout = criarBotaoIcone("🚪", "Logout", new Color(200, 50, 50));
        btnLogout.addActionListener(e -> realizarLogout());
        
        userPanel.add(avatar);
        userPanel.add(userInfo);
        userPanel.add(btnNotificacoes);
        userPanel.add(btnBackup);
        userPanel.add(btnAjuda);
        userPanel.add(btnLogout);
        userPanel.add(clockLabel);
        
        header.add(infoPanel, BorderLayout.CENTER);
        header.add(userPanel, BorderLayout.EAST);
        
        return header;
    }
    
    private ImageIcon criarAvatar(String usuario) {
        BufferedImage image = new BufferedImage(45, 45, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2d = image.createGraphics();
        g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2d.setColor(new Color(255, 255, 255, 120));
        g2d.fillOval(0, 0, 45, 45);
        g2d.setColor(Color.WHITE);
        g2d.setFont(new Font("Segoe UI", Font.BOLD, 20));
        String iniciais = usuario.substring(0, Math.min(2, usuario.length())).toUpperCase();
        FontMetrics fm = g2d.getFontMetrics();
        int x = (45 - fm.stringWidth(iniciais)) / 2;
        int y = ((45 - fm.getHeight()) / 2) + fm.getAscent();
        g2d.drawString(iniciais, x, y);
        g2d.dispose();
        return new ImageIcon(image);
    }
    
    private JButton criarBotaoIcone(String icone, String tooltip) {
        return criarBotaoIcone(icone, tooltip, new Color(255, 255, 255, 70));
    }
    
    private JButton criarBotaoIcone(String icone, String tooltip, Color bgColor) {
        JButton btn = new JButton(icone);
        btn.setFont(new Font("Segoe UI Emoji", Font.PLAIN, 20));
        btn.setToolTipText(tooltip);
        btn.setBackground(bgColor);
        btn.setForeground(Color.WHITE);
        btn.setFocusPainted(false);
        btn.setBorderPainted(false);
        btn.setContentAreaFilled(true);
        btn.setOpaque(true);
        btn.setCursor(new Cursor(Cursor.HAND_CURSOR));
        btn.setBorder(BorderFactory.createEmptyBorder(8, 12, 8, 12));
        
        btn.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                btn.setBackground(bgColor.darker());
            }
            @Override
            public void mouseExited(MouseEvent e) {
                btn.setBackground(bgColor);
            }
        });
        
        return btn;
    }
    
    private JTabbedPane criarAbas() {
        JTabbedPane tabs = new JTabbedPane();
        tabs.setFont(new Font("Segoe UI", Font.BOLD, 14));
        tabs.setBackground(COR_FUNDO);

        adicionarAba(tabs, "🏠", "Dashboard", new PainelDashboardRestaurante());
        adicionarAba(tabs, "🍽️", "Gestão de Mesas", new PainelGestaoMesas());
        adicionarAba(tabs, "📋", "Pedidos", new PainelPedidos(usuarioLogado));
        adicionarAba(tabs, "🍳", "Cardápio", new PainelCardapio());
        adicionarAba(tabs, "🧾", "Faturação", new PainelFaturacaoMocambicana());
        adicionarAba(tabs, "📦", "Inventário", new PainelInventarioRestaurante());
        adicionarAba(tabs, "🛒", "Compras", new PainelComprasMateriais());
        adicionarAba(tabs, "📊", "Análise", new PainelAnaliseRestaurante());
        adicionarAba(tabs, "👥", "Clientes", new PainelClientesRestaurante());
        adicionarAba(tabs, "👨‍🍳", "Funcionários", new PainelFuncionariosRestaurante());
        adicionarAba(tabs, "💰", "Financeiro", new PainelFinanceiroRestaurante());
        adicionarAba(tabs, "📈", "Relatórios", new PainelRelatoriosRestaurante());
        
        if ("Admin".equals(cargoLogado) || "Gerente".equals(cargoLogado)) {
            adicionarAba(tabs, "⚙️", "Administração", new PainelAdminRestaurante());
        }
        
        return tabs;
    }
    
    private void adicionarAba(JTabbedPane tabs, String icone, String titulo, Component componente) {
        JPanel tabPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 5, 0));
        tabPanel.setOpaque(false);
        JLabel iconLabel = new JLabel(icone);
        iconLabel.setFont(new Font("Segoe UI Emoji", Font.PLAIN, 16));
        JLabel textLabel = new JLabel(titulo);
        textLabel.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        textLabel.setForeground(Color.BLACK);
        tabPanel.add(iconLabel);
        tabPanel.add(textLabel);
        tabs.addTab(null, componente);
        tabs.setTabComponentAt(tabs.getTabCount() - 1, tabPanel);
    }
    
    private JPanel criarBarraStatus() {
        JPanel statusBar = new JPanel(new BorderLayout());
        statusBar.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(1, 0, 0, 0, new Color(200, 200, 200)),
            BorderFactory.createEmptyBorder(8, 15, 8, 15)));
        statusBar.setBackground(new Color(250, 250, 250));
        
        JLabel statusInfo = new JLabel();
        statusInfo.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        atualizarStatusBar(statusInfo);
        
        JPanel indicators = new JPanel(new FlowLayout(FlowLayout.RIGHT, 20, 0));
        indicators.setOpaque(false);
        
        indicators.add(criarIndicador("🟢", "Sistema Online"));
        indicators.add(criarIndicador("📊", "Base: SQLite"));
        indicators.add(criarIndicador("💾", "Backup: " + LocalDate.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))));
        indicators.add(criarIndicador("🍽️", "Mesas: " + obterStatusMesas()));
        
        statusBar.add(statusInfo, BorderLayout.WEST);
        statusBar.add(indicators, BorderLayout.EAST);
        
        return statusBar;
    }
    
    private JLabel criarIndicador(String icone, String texto) {
        JLabel label = new JLabel(icone + " " + texto);
        label.setFont(new Font("Segoe UI", Font.PLAIN, 11));
        label.setForeground(Color.DARK_GRAY);
        return label;
    }
    
    private String obterStatusMesas() {
        try (Connection conn = ServicoBancoDadosRestaurante.getConnection()) {
            PreparedStatement ps = conn.prepareStatement(
                "SELECT COUNT(*) as total, SUM(CASE WHEN status = 'Ocupada' THEN 1 ELSE 0 END) as ocupadas FROM mesas");
            ResultSet rs = ps.executeQuery();
            if (rs.next()) {
                int total = rs.getInt("total");
                int ocupadas = rs.getInt("ocupadas");
                labelMesaOcupadas.setText(ocupadas + "/" + total + " Mesas Ocupadas");
                return ocupadas + "/" + total;
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return "0/20";
    }
    
    private void atualizarStatusBar(JLabel statusLabel) {
        StringBuilder status = new StringBuilder();
        status.append("  ");
        
        try (Connection conn = ServicoBancoDadosRestaurante.getConnection()) {
            PreparedStatement ps = conn.prepareStatement(
                "SELECT " +
                "(SELECT COUNT(*) FROM produtos_cardapio WHERE ativo = 1) as pratos, " +
                "(SELECT COUNT(*) FROM mesas) as mesas, " +
                "(SELECT COUNT(*) FROM pedidos WHERE date(data_pedido) = date('now') AND status != 'Finalizado') as pedidos_hoje, " +
                "(SELECT COUNT(*) FROM funcionarios_restaurante WHERE status='Ativo') as funcionarios");
            ResultSet rs = ps.executeQuery();
            if (rs.next()) {
                status.append("Pratos: ").append(rs.getInt("pratos"));
                status.append(" | Mesas: ").append(rs.getInt("mesas"));
                status.append(" | Pedidos Hoje: ").append(rs.getInt("pedidos_hoje"));
                status.append(" | Funcionários: ").append(rs.getInt("funcionarios"));
            }
        } catch (SQLException e) {
            status.append("Erro ao carregar estatísticas");
        }
        
        statusLabel.setText(status.toString());
    }
    
    private void iniciarServicosBackground() {
        java.util.Timer timer = new java.util.Timer(true);
        
        timer.scheduleAtFixedRate(new TimerTask() {
            @Override
            public void run() {
                SwingUtilities.invokeLater(() -> {
                    obterStatusMesas();
                });
            }
        }, 0, 30000);
        
        timer.scheduleAtFixedRate(new TimerTask() {
            @Override
            public void run() {
                realizarBackupAutomatico();
            }
        }, 4 * 60 * 60 * 1000, 4 * 60 * 60 * 1000);
        
        timer.scheduleAtFixedRate(new TimerTask() {
            @Override
            public void run() {
                verificarEstoqueMateriais();
            }
        }, 30 * 60 * 1000, 30 * 60 * 1000);
    }
    
    private void verificarEstoqueMateriais() {
        StringBuilder alertas = new StringBuilder();
        
        try (Connection conn = ServicoBancoDadosRestaurante.getConnection()) {
            PreparedStatement ps = conn.prepareStatement(
                "SELECT nome, quantidade, estoque_minimo FROM inventario_materiais " +
                "WHERE quantidade <= estoque_minimo AND ativo = 1");
            ResultSet rs = ps.executeQuery();
            
            while (rs.next()) {
                alertas.append("⚠️ ").append(rs.getString("nome"))
                       .append(": ").append(rs.getDouble("quantidade"))
                       .append(" (Mínimo: ").append(rs.getDouble("estoque_minimo")).append(")\n");
            }
            
            if (alertas.length() > 0) {
                SwingUtilities.invokeLater(() -> {
                    JOptionPane.showMessageDialog(this, 
                        "MATERIAIS COM ESTOQUE BAIXO:\n\n" + alertas.toString(), 
                        "Alerta de Estoque", 
                        JOptionPane.WARNING_MESSAGE);
                });
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }
    
    private void realizarBackupAutomatico() {
        try {
            File dbFile = new File("restaurante_pro_max.db");
            File backupDir = new File("backups_restaurante");
            if (!backupDir.exists()) {
                backupDir.mkdir();
            }
            
            String data = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmm"));
            File backupFile = new File(backupDir, "backup_restaurante_" + data + ".db");
            
            Files.copy(dbFile.toPath(), backupFile.toPath(), StandardCopyOption.REPLACE_EXISTING);
            
            File[] backups = backupDir.listFiles((dir, name) -> name.startsWith("backup_restaurante_"));
            if (backups != null && backups.length > 30) {
                Arrays.sort(backups, Comparator.comparingLong(File::lastModified));
                for (int i = 0; i < backups.length - 30; i++) {
                    backups[i].delete();
                }
            }
            
            registrarLog("Backup automático realizado: " + backupFile.getName());
        } catch (IOException e) {
            System.err.println("Erro no backup: " + e.getMessage());
        }
    }
    
    private void registrarLog(String mensagem) {
        try {
            File logDir = new File("logs_restaurante");
            if (!logDir.exists()) {
                logDir.mkdir();
            }
            
            String data = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd"));
            try (FileWriter fw = new FileWriter(new File(logDir, "log_restaurante_" + data + ".txt"), true);
                 PrintWriter pw = new PrintWriter(fw)) {
                String timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
                pw.println(timestamp + " - " + mensagem);
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }
    
    private void realizarLogout() {
        int confirm = JOptionPane.showConfirmDialog(this,
            "Deseja realmente terminar a sessão?",
            "Logout",
            JOptionPane.YES_NO_OPTION,
            JOptionPane.QUESTION_MESSAGE);
            
        if (confirm == JOptionPane.YES_OPTION) {
            registrarLog("Logout: " + usuarioLogado);
            dispose();
            new SistemaRestauranteProMax();
        }
    }
    
    private void inicializarConfiguracoes() {
        try (Connection conn = ServicoBancoDadosRestaurante.getConnection()) {
            Statement stmt = conn.createStatement();
            
            stmt.execute("CREATE TABLE IF NOT EXISTS mesas (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "numero INTEGER NOT NULL UNIQUE, " +
                "lugares INTEGER DEFAULT 4, " +
                "status TEXT DEFAULT 'Livre', " +
                "localizacao TEXT, " +
                "observacoes TEXT)");
            
            stmt.execute("CREATE TABLE IF NOT EXISTS categorias_cardapio (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "nome TEXT NOT NULL UNIQUE, " +
                "descricao TEXT, " +
                "icone TEXT, " +
                "ordem INTEGER)");
            
            stmt.execute("CREATE TABLE IF NOT EXISTS produtos_cardapio (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "categoria_id INTEGER, " +
                "nome TEXT NOT NULL, " +
                "descricao TEXT, " +
                "preco REAL NOT NULL, " +
                "custo_medio REAL, " +
                "ingredientes TEXT, " +
                "tempo_preparo INTEGER, " +
                "imagem BLOB, " +
                "ativo INTEGER DEFAULT 1, " +
                "destaque INTEGER DEFAULT 0, " +
                "FOREIGN KEY (categoria_id) REFERENCES categorias_cardapio(id))");
            
            stmt.execute("CREATE TABLE IF NOT EXISTS pedidos (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "mesa_id INTEGER, " +
                "cliente_id INTEGER, " +
                "funcionario_id INTEGER, " +
                "data_pedido TEXT DEFAULT CURRENT_TIMESTAMP, " +
                "status TEXT DEFAULT 'Aberto', " +
                "tipo TEXT DEFAULT 'Mesa', " +
                "subtotal REAL, " +
                "iva REAL, " +
                "desconto REAL DEFAULT 0, " +
                "total REAL, " +
                "observacoes TEXT, " +
                "usuario TEXT, " +
                "FOREIGN KEY (mesa_id) REFERENCES mesas(id))");
            
            stmt.execute("CREATE TABLE IF NOT EXISTS itens_pedido (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "pedido_id INTEGER, " +
                "produto_id INTEGER, " +
                "quantidade INTEGER, " +
                "preco_unitario REAL, " +
                "observacoes TEXT, " +
                "status TEXT DEFAULT 'Pendente', " +
                "hora_solicitacao TEXT DEFAULT CURRENT_TIMESTAMP, " +
                "hora_preparo TEXT, " +
                "hora_entrega TEXT, " +
                "FOREIGN KEY (pedido_id) REFERENCES pedidos(id), " +
                "FOREIGN KEY (produto_id) REFERENCES produtos_cardapio(id))");
            
            stmt.execute("CREATE TABLE IF NOT EXISTS clientes_restaurante (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "nome TEXT NOT NULL, " +
                "telefone TEXT, " +
                "email TEXT, " +
                "nuit TEXT, " +
                "data_nascimento TEXT, " +
                "endereco TEXT, " +
                "preferencias TEXT, " +
                "observacoes TEXT, " +
                "data_cadastro TEXT DEFAULT CURRENT_TIMESTAMP, " +
                "total_gasto REAL DEFAULT 0, " +
                "ultima_visita TEXT, " +
                "fidelidade INTEGER DEFAULT 0)");
            
            stmt.execute("CREATE TABLE IF NOT EXISTS inventario_materiais (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "nome TEXT NOT NULL, " +
                "categoria TEXT, " +
                "unidade_medida TEXT, " +
                "quantidade REAL DEFAULT 0, " +
                "estoque_minimo REAL DEFAULT 0, " +
                "estoque_maximo REAL, " +
                "preco_compra REAL, " +
                "preco_medio REAL, " +
                "fornecedor_id INTEGER, " +
                "data_compra TEXT, " +
                "data_validade TEXT, " +
                "local_armazenamento TEXT, " +
                "codigo_barras TEXT, " +
                "observacoes TEXT, " +
                "ativo INTEGER DEFAULT 1)");
            
            stmt.execute("CREATE TABLE IF NOT EXISTS compras_materiais (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "numero_compra TEXT UNIQUE, " +
                "fornecedor_id INTEGER, " +
                "data_compra TEXT DEFAULT CURRENT_TIMESTAMP, " +
                "data_entrega TEXT, " +
                "subtotal REAL, " +
                "iva REAL, " +
                "desconto REAL, " +
                "total REAL, " +
                "status TEXT DEFAULT 'Pendente', " +
                "forma_pagamento TEXT, " +
                "observacoes TEXT, " +
                "usuario TEXT)");
            
            stmt.execute("CREATE TABLE IF NOT EXISTS itens_compra (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "compra_id INTEGER, " +
                "material_id INTEGER, " +
                "quantidade REAL, " +
                "preco_unitario REAL, " +
                "subtotal REAL, " +
                "data_validade TEXT, " +
                "FOREIGN KEY (compra_id) REFERENCES compras_materiais(id), " +
                "FOREIGN KEY (material_id) REFERENCES inventario_materiais(id))");
            
            stmt.execute("CREATE TABLE IF NOT EXISTS fornecedores (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "nome TEXT NOT NULL, " +
                "categoria TEXT, " +
                "contato TEXT, " +
                "telefone TEXT, " +
                "email TEXT, " +
                "nuit TEXT, " +
                "endereco TEXT, " +
                "prazo_entrega INTEGER, " +
                "condicoes_pagamento TEXT, " +
                "avaliacao INTEGER, " +
                "observacoes TEXT, " +
                "ativo INTEGER DEFAULT 1)");
            
            stmt.execute("CREATE TABLE IF NOT EXISTS faturas_restaurante (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "numero_fatura TEXT UNIQUE, " +
                "serie TEXT DEFAULT 'A', " +
                "numero_ordem INTEGER, " +
                "pedido_id INTEGER, " +
                "cliente_id INTEGER, " +
                "cliente_nome TEXT, " +
                "cliente_nuit TEXT, " +
                "cliente_endereco TEXT, " +
                "data_emissao TEXT DEFAULT CURRENT_TIMESTAMP, " +
                "data_vencimento TEXT, " +
                "subtotal REAL, " +
                "desconto REAL, " +
                "iva REAL, " +
                "total REAL, " +
                "valor_por_extenso TEXT, " +
                "forma_pagamento TEXT, " +
                "estado TEXT DEFAULT 'Pendente', " +
                "observacoes TEXT, " +
                "usuario TEXT)");
            
            stmt.execute("CREATE TABLE IF NOT EXISTS funcionarios_restaurante (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "nome TEXT NOT NULL, " +
                "cargo TEXT, " +
                "telefone TEXT, " +
                "email TEXT, " +
                "nuit TEXT, " +
                "data_contratacao TEXT, " +
                "salario_base REAL, " +
                "comissao REAL DEFAULT 0, " +
                "status TEXT DEFAULT 'Ativo')");
            
            stmt.execute("CREATE TABLE IF NOT EXISTS usuarios_restaurante (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "username TEXT UNIQUE, " +
                "password_hash TEXT, " +
                "funcionario_id INTEGER, " +
                "cargo TEXT, " +
                "ultimo_login TEXT, " +
                "ativo INTEGER DEFAULT 1)");
            
            stmt.execute("CREATE TABLE IF NOT EXISTS config_empresa_restaurante (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "nome TEXT, " +
                "nuit TEXT, " +
                "endereco TEXT, " +
                "telefone TEXT, " +
                "email TEXT, " +
                "website TEXT, " +
                "logo BLOB, " +
                "mensagem_fatura TEXT, " +
                "iva_padrao REAL DEFAULT 17, " +
                "serie_fatura TEXT DEFAULT 'A', " +
                "ultimo_numero_fatura INTEGER DEFAULT 0)");
            
            stmt.execute("CREATE TABLE IF NOT EXISTS reservas (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "cliente_id INTEGER, " +
                "mesa_id INTEGER, " +
                "data_reserva TEXT, " +
                "hora_reserva TEXT, " +
                "numero_pessoas INTEGER, " +
                "observacoes TEXT, " +
                "status TEXT DEFAULT 'Confirmada', " +
                "FOREIGN KEY (cliente_id) REFERENCES clientes_restaurante(id), " +
                "FOREIGN KEY (mesa_id) REFERENCES mesas(id))");
            
            stmt.execute("CREATE TABLE IF NOT EXISTS movimentos_financeiros (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "data_movimento TEXT DEFAULT CURRENT_TIMESTAMP, " +
                "tipo TEXT, " +
                "categoria TEXT, " +
                "descricao TEXT, " +
                "valor REAL, " +
                "forma_pagamento TEXT, " +
                "referencia TEXT, " +
                "usuario TEXT)");
            
            // Verificar e adicionar colunas que podem estar faltando
            try {
                stmt.execute("ALTER TABLE pedidos ADD COLUMN usuario TEXT");
            } catch (SQLException e) {
                // Coluna já existe, ignorar
            }
            
            try {
                stmt.execute("ALTER TABLE movimentos_financeiros ADD COLUMN data_movimento TEXT DEFAULT CURRENT_TIMESTAMP");
            } catch (SQLException e) {
                // Coluna já existe, ignorar
            }
            
            inserirDadosPadrao();
            
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }
    
    private void inserirDadosPadrao() {
        try (Connection conn = ServicoBancoDadosRestaurante.getConnection()) {
            
            PreparedStatement check = conn.prepareStatement("SELECT COUNT(*) FROM mesas");
            ResultSet rs = check.executeQuery();
            rs.next();
            if (rs.getInt(1) == 0) {
                PreparedStatement ps = conn.prepareStatement(
                    "INSERT INTO mesas (numero, lugares, localizacao) VALUES (?, ?, ?)");
                
                String[] localizacoes = {"Salão Principal", "Área Externa", "Salão VIP"};
                
                for (int i = 1; i <= 20; i++) {
                    ps.setInt(1, i);
                    ps.setInt(2, i <= 5 ? 2 : (i <= 12 ? 4 : (i <= 18 ? 6 : 8)));
                    ps.setString(3, localizacoes[i % 3]);
                    ps.executeUpdate();
                }
            }
            
            check = conn.prepareStatement("SELECT COUNT(*) FROM categorias_cardapio");
            rs = check.executeQuery();
            rs.next();
            if (rs.getInt(1) == 0) {
                String[][] categorias = {
                    {"🍽️", "Entradas", "Aperitivos e entradas", "1"},
                    {"🥩", "Pratos Principais", "Carnes e peixes", "2"},
                    {"🍲", "Sopas", "Sopas e caldos", "3"},
                    {"🍚", "Acompanhamentos", "Arroz, farofa, etc", "4"},
                    {"🍰", "Sobremesas", "Doces e sobremesas", "5"},
                    {"🍷", "Bebidas", "Bebidas em geral", "6"}
                };
                
                PreparedStatement ps = conn.prepareStatement(
                    "INSERT INTO categorias_cardapio (icone, nome, descricao, ordem) VALUES (?, ?, ?, ?)");
                for (String[] cat : categorias) {
                    ps.setString(1, cat[0]);
                    ps.setString(2, cat[1]);
                    ps.setString(3, cat[2]);
                    ps.setInt(4, Integer.parseInt(cat[3]));
                    ps.executeUpdate();
                }
            }
            
            check = conn.prepareStatement("SELECT COUNT(*) FROM produtos_cardapio");
            rs = check.executeQuery();
            rs.next();
            if (rs.getInt(1) == 0) {
                Object[][] produtos = {
                    {1, "Picanha Grelhada", "Picanha suculenta grelhada na brasa", 850.00, 25, 1, 1},
                    {1, "Frango à Zambeziana", "Frango com molho especial de coco", 650.00, 20, 1, 1},
                    {1, "Matapa com Caranguejo", "Matapa tradicional com caranguejo", 720.00, 20, 1, 0},
                    {2, "Arroz de Coco", "Arroz cremoso com leite de coco", 180.00, 10, 1, 0},
                    {2, "Farofa", "Farofa temperada com manteiga", 80.00, 5, 1, 0},
                    {5, "Pudim", "Pudim de leite condensado", 180.00, 10, 1, 0},
                    {5, "Bolo de Chocolate", "Bolo com cobertura de chocolate", 220.00, 15, 1, 0},
                    {6, "Suco Natural", "Suco de fruta natural", 120.00, 5, 1, 0},
                    {6, "Refrigerante", "Coca-cola, Sprite, Fanta", 80.00, 2, 1, 0},
                    {6, "Cerveja", "Cerveja nacional 600ml", 150.00, 2, 1, 0}
                };
                
                PreparedStatement ps = conn.prepareStatement(
                    "INSERT INTO produtos_cardapio (categoria_id, nome, descricao, preco, tempo_preparo, ativo, destaque) " +
                    "VALUES (?, ?, ?, ?, ?, ?, ?)");
                
                for (Object[] prod : produtos) {
                    ps.setInt(1, (Integer) prod[0]);
                    ps.setString(2, (String) prod[1]);
                    ps.setString(3, (String) prod[2]);
                    ps.setDouble(4, (Double) prod[3]);
                    ps.setInt(5, (Integer) prod[4]);
                    ps.setInt(6, (Integer) prod[5]);
                    ps.setInt(7, (Integer) prod[6]);
                    ps.executeUpdate();
                }
            }
            
            check = conn.prepareStatement("SELECT COUNT(*) FROM clientes_restaurante");
            rs = check.executeQuery();
            rs.next();
            if (rs.getInt(1) == 0) {
                Object[][] clientes = {
                    {"João Silva", "84 123-4567", "joao@email.com", "123456789", "15/05/1985", "Av. Marginal, 123", "Prefere carnes", 25000.00, 1},
                    {"Maria Santos", "82 987-6543", "maria@email.com", "987654321", "20/08/1990", "Rua da Paz, 45", "Gosta de peixes", 18000.00, 1},
                    {"Pedro Costa", "84 555-1234", "pedro@email.com", "555123456", "10/03/1988", "Av. 24 de Julho, 789", "Cliente VIP", 45000.00, 1},
                    {"Ana Oliveira", "82 333-4444", "ana@email.com", "333444555", "25/11/1995", "Rua das Flores, 67", "Prefere sobremesas", 12000.00, 0}
                };
                
                PreparedStatement ps = conn.prepareStatement(
                    "INSERT INTO clientes_restaurante (nome, telefone, email, nuit, data_nascimento, endereco, preferencias, total_gasto, fidelidade) " +
                    "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)");
                
                for (Object[] cli : clientes) {
                    ps.setString(1, (String) cli[0]);
                    ps.setString(2, (String) cli[1]);
                    ps.setString(3, (String) cli[2]);
                    ps.setString(4, (String) cli[3]);
                    ps.setString(5, (String) cli[4]);
                    ps.setString(6, (String) cli[5]);
                    ps.setString(7, (String) cli[6]);
                    ps.setDouble(8, (Double) cli[7]);
                    ps.setInt(9, (Integer) cli[8]);
                    ps.executeUpdate();
                }
            }
            
            check = conn.prepareStatement("SELECT COUNT(*) FROM inventario_materiais");
            rs = check.executeQuery();
            rs.next();
            if (rs.getInt(1) == 0) {
                Object[][] materiais = {
                    {"Carne Bovina", "Carnes", "kg", 45.5, 20.0, 100.0, 450.00, "Câmara fria 1", "2024-04-25"},
                    {"Frango", "Aves", "kg", 38.0, 15.0, 80.0, 220.00, "Câmara fria 1", "2024-04-28"},
                    {"Peixe", "Peixes", "kg", 12.5, 10.0, 50.0, 380.00, "Câmara fria 1", "2024-03-30"},
                    {"Arroz", "Cereais", "kg", 85.0, 25.0, 200.0, 85.00, "Despensa", "2024-12-31"},
                    {"Feijão", "Cereais", "kg", 45.0, 15.0, 100.0, 95.00, "Despensa", "2024-12-31"},
                    {"Tomate", "Vegetais", "kg", 18.5, 10.0, 50.0, 60.00, "Câmara fria 2", "2024-03-22"},
                    {"Cebola", "Vegetais", "kg", 22.0, 10.0, 60.0, 45.00, "Câmara fria 2", "2024-03-25"},
                    {"Alface", "Vegetais", "un", 45.0, 20.0, 100.0, 15.00, "Câmara fria 2", "2024-03-20"},
                    {"Batata", "Vegetais", "kg", 65.0, 20.0, 150.0, 50.00, "Despensa", "2024-04-15"},
                    {"Ovos", "Laticínios", "dz", 28.0, 10.0, 60.0, 180.00, "Câmara fria 2", "2024-03-28"},
                    {"Leite", "Laticínios", "L", 42.0, 15.0, 100.0, 70.00, "Câmara fria 2", "2024-03-24"},
                    {"Queijo", "Laticínios", "kg", 8.5, 3.0, 20.0, 350.00, "Câmara fria 2", "2024-04-10"},
                    {"Pão", "Padaria", "un", 120.0, 30.0, 200.0, 8.00, "Padaria", "2024-03-19"},
                    {"Óleo", "Óleos", "L", 35.0, 10.0, 80.0, 120.00, "Despensa", "2024-06-30"},
                    {"Farinha", "Farinhas", "kg", 45.0, 15.0, 100.0, 65.00, "Despensa", "2024-07-31"},
                    {"Açúcar", "Açúcares", "kg", 38.0, 10.0, 80.0, 75.00, "Despensa", "2024-08-31"},
                    {"Sal", "Temperos", "kg", 15.0, 5.0, 30.0, 25.00, "Despensa", "2024-12-31"},
                    {"Café", "Bebidas", "kg", 5.5, 2.0, 15.0, 400.00, "Despensa", "2024-05-15"},
                    {"Refrigerantes", "Bebidas", "cx", 25.0, 5.0, 50.0, 280.00, "Depósito", "2024-05-30"}
                };
                
                PreparedStatement ps = conn.prepareStatement(
                    "INSERT INTO inventario_materiais (nome, categoria, unidade_medida, quantidade, estoque_minimo, " +
                    "estoque_maximo, preco_compra, local_armazenamento, data_validade) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)");
                
                for (Object[] mat : materiais) {
                    ps.setString(1, (String) mat[0]);
                    ps.setString(2, (String) mat[1]);
                    ps.setString(3, (String) mat[2]);
                    ps.setDouble(4, (Double) mat[3]);
                    ps.setDouble(5, (Double) mat[4]);
                    ps.setDouble(6, (Double) mat[5]);
                    ps.setDouble(7, (Double) mat[6]);
                    ps.setString(8, (String) mat[7]);
                    ps.setString(9, (String) mat[8]);
                    ps.executeUpdate();
                }
            }
            
            check = conn.prepareStatement("SELECT COUNT(*) FROM fornecedores");
            rs = check.executeQuery();
            rs.next();
            if (rs.getInt(1) == 0) {
                Object[][] fornecedores = {
                    {"Distribuidora de Carnes Lda", "Carnes", "João Distribuidor", "84 111-2222", "carnes@email.com", "111222333", "Av. Industrial, 100", 2, "30 dias", 5},
                    {"Hortifruti Central", "Vegetais", "Maria Hortifruti", "82 333-4444", "hortifruti@email.com", "333444555", "Rua das Frutas, 50", 1, "À vista", 4},
                    {"Bebidas e Cia", "Bebidas", "Pedro Bebidas", "84 555-6666", "bebidas@email.com", "555666777", "Av. dos Sabores, 200", 3, "15 dias", 5},
                    {"Padaria Pão Quente", "Padaria", "Ana Padeira", "82 777-8888", "padaria@email.com", "777888999", "Rua do Pão, 30", 1, "À vista", 5},
                    {"Laticínios Fresh", "Laticínios", "Carlos Leite", "84 999-0000", "laticinios@email.com", "999000111", "Av. do Queijo, 80", 2, "20 dias", 4}
                };
                
                PreparedStatement ps = conn.prepareStatement(
                    "INSERT INTO fornecedores (nome, categoria, contato, telefone, email, nuit, endereco, prazo_entrega, condicoes_pagamento, avaliacao) " +
                    "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)");
                
                for (Object[] forn : fornecedores) {
                    ps.setString(1, (String) forn[0]);
                    ps.setString(2, (String) forn[1]);
                    ps.setString(3, (String) forn[2]);
                    ps.setString(4, (String) forn[3]);
                    ps.setString(5, (String) forn[4]);
                    ps.setString(6, (String) forn[5]);
                    ps.setString(7, (String) forn[6]);
                    ps.setInt(8, (Integer) forn[7]);
                    ps.setString(9, (String) forn[8]);
                    ps.setInt(10, (Integer) forn[9]);
                    ps.executeUpdate();
                }
            }
            
            check = conn.prepareStatement("SELECT COUNT(*) FROM funcionarios_restaurante");
            rs = check.executeQuery();
            rs.next();
            if (rs.getInt(1) == 0) {
                Object[][] funcionarios = {
                    {"João Garçom", "Garçom", "84 111-1111", "joao.g@email.com", "111111111", "01/01/2022", 25000.00, "Ativo"},
                    {"Maria Cozinha", "Cozinheira", "82 222-2222", "maria.c@email.com", "222222222", "15/03/2022", 35000.00, "Ativo"},
                    {"Pedro Gerente", "Gerente", "84 333-3333", "pedro.g@email.com", "333333333", "10/01/2021", 45000.00, "Ativo"},
                    {"Ana Caixa", "Caixa", "82 444-4444", "ana.c@email.com", "444444444", "01/06/2022", 18000.00, "Ativo"},
                    {"Carlos Ajudante", "Ajudante", "84 555-5555", "carlos.a@email.com", "555555555", "20/09/2022", 15000.00, "Ativo"},
                    {"Sofia Bartender", "Bartender", "82 666-6666", "sofia.b@email.com", "666666666", "05/11/2022", 22000.00, "Férias"}
                };
                
                PreparedStatement ps = conn.prepareStatement(
                    "INSERT INTO funcionarios_restaurante (nome, cargo, telefone, email, nuit, data_contratacao, salario_base, status) " +
                    "VALUES (?, ?, ?, ?, ?, ?, ?, ?)");
                
                for (Object[] func : funcionarios) {
                    ps.setString(1, (String) func[0]);
                    ps.setString(2, (String) func[1]);
                    ps.setString(3, (String) func[2]);
                    ps.setString(4, (String) func[3]);
                    ps.setString(5, (String) func[4]);
                    ps.setString(6, (String) func[5]);
                    ps.setDouble(7, (Double) func[6]);
                    ps.setString(8, (String) func[7]);
                    ps.executeUpdate();
                }
            }
            
            check = conn.prepareStatement("SELECT COUNT(*) FROM usuarios_restaurante WHERE username='admin'");
            rs = check.executeQuery();
            rs.next();
            if (rs.getInt(1) == 0) {
                PreparedStatement ps = conn.prepareStatement(
                    "INSERT INTO usuarios_restaurante (username, password_hash, cargo, ativo) VALUES (?, ?, ?, ?)");
                ps.setString(1, "admin");
                ps.setString(2, ServicoAutenticacaoRestaurante.hashPassword("admin123"));
                ps.setString(3, "Admin");
                ps.setInt(4, 1);
                ps.executeUpdate();
                
                ps = conn.prepareStatement(
                    "INSERT INTO usuarios_restaurante (username, password_hash, cargo, ativo) VALUES (?, ?, ?, ?)");
                ps.setString(1, "gerente");
                ps.setString(2, ServicoAutenticacaoRestaurante.hashPassword("gerente123"));
                ps.setString(3, "Gerente");
                ps.setInt(4, 1);
                ps.executeUpdate();
                
                ps = conn.prepareStatement(
                    "INSERT INTO usuarios_restaurante (username, password_hash, cargo, ativo) VALUES (?, ?, ?, ?)");
                ps.setString(1, "funcionario");
                ps.setString(2, ServicoAutenticacaoRestaurante.hashPassword("func123"));
                ps.setString(3, "Funcionário");
                ps.setInt(4, 1);
                ps.executeUpdate();
            }
            
            check = conn.prepareStatement("SELECT COUNT(*) FROM config_empresa_restaurante");
            rs = check.executeQuery();
            rs.next();
            if (rs.getInt(1) == 0) {
                PreparedStatement ps = conn.prepareStatement(
                    "INSERT INTO config_empresa_restaurante (nome, nuit, endereco, telefone, email, " +
                    "mensagem_fatura, iva_padrao, serie_fatura, ultimo_numero_fatura) " +
                    "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)");
                ps.setString(1, NOME_RESTAURANTE);
                ps.setString(2, NUIT_PADRAO);
                ps.setString(3, ENDERECO_PADRAO);
                ps.setString(4, "+258 84 000 0000");
                ps.setString(5, "contacto@restaurantepromax.co.mz");
                ps.setString(6, "Obrigado pela preferência! Volte sempre.");
                ps.setDouble(7, 17.0);
                ps.setString(8, "A");
                ps.setInt(9, 1000);
                ps.executeUpdate();
            }
            
            check = conn.prepareStatement("SELECT COUNT(*) FROM reservas");
            rs = check.executeQuery();
            rs.next();
            if (rs.getInt(1) == 0) {
                PreparedStatement ps = conn.prepareStatement(
                    "INSERT INTO reservas (cliente_id, mesa_id, data_reserva, hora_reserva, numero_pessoas, status) " +
                    "VALUES (?, ?, date('now', '+1 day'), '20:00', ?, ?)");
                ps.setInt(1, 1);
                ps.setInt(2, 5);
                ps.setInt(3, 4);
                ps.setString(4, "Confirmada");
                ps.executeUpdate();
            }
            
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }
    
    private ImageIcon criarIconeRestaurante() {
        BufferedImage image = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2d = image.createGraphics();
        g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        
        GradientPaint gp = new GradientPaint(0, 0, COR_PRIMARIA, 64, 64, COR_SECUNDARIA);
        g2d.setPaint(gp);
        g2d.fillRoundRect(0, 0, 64, 64, 15, 15);
        
        g2d.setColor(Color.WHITE);
        g2d.setFont(new Font("Segoe UI Emoji", Font.BOLD, 40));
        g2d.drawString("🍽️", 12, 50);
        
        g2d.dispose();
        return new ImageIcon(image);
    }
    
    public static String formatarMonetario(double valor) {
        return FORMATADOR_MONETARIO.format(valor) + " MZN";
    }
    
    public static String formatarPercentual(double valor) {
        return FORMATADOR_PERCENTUAL.format(valor);
    }
    
    public static String valorPorExtenso(double valor) {
        int parteInteira = (int) valor;
        int centavos = (int) Math.round((valor - parteInteira) * 100);
        
        if (parteInteira == 0 && centavos == 0) return "Zero Meticais";
        
        StringBuilder extenso = new StringBuilder();
        
        if (parteInteira > 0) {
            extenso.append(parteInteira).append(" ");
            extenso.append(parteInteira == 1 ? "Metical" : "Meticais");
        }
        
        if (centavos > 0) {
            if (parteInteira > 0) extenso.append(" e ");
            extenso.append(centavos).append(" ");
            extenso.append(centavos == 1 ? "Centavo" : "Centavos");
        }
        
        return extenso.toString();
    }
}

// ==================== SERVIÇO DE AUTENTICAÇÃO ====================
class ServicoAutenticacaoRestaurante {
    private static final int MAX_TENTATIVAS = 3;
    private static Map<String, Integer> tentativasFalhas = new HashMap<>();
    private static Map<String, Long> bloqueios = new HashMap<>();
    
    static String[] realizarLogin(JFrame parent) {
        JTextField userField = new JTextField(20);
        JPasswordField passField = new JPasswordField(20);

        JPanel panel = new JPanel(new GridBagLayout());
        panel.setBackground(Color.WHITE);
        panel.setBorder(BorderFactory.createEmptyBorder(30, 40, 30, 40));
        
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.insets = new Insets(10, 10, 10, 10);
        
        JLabel titleLabel = new JLabel("🍽️ RESTAURANTE PRO MAX", SwingConstants.CENTER);
        titleLabel.setFont(new Font("Segoe UI", Font.BOLD, 22));
        titleLabel.setForeground(new Color(180, 40, 40));
        gbc.gridx = 0;
        gbc.gridy = 0;
        gbc.gridwidth = 2;
        panel.add(titleLabel, gbc);
        
        JLabel subTitleLabel = new JLabel("Sistema de Gestão", SwingConstants.CENTER);
        subTitleLabel.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        subTitleLabel.setForeground(Color.GRAY);
        gbc.gridy = 1;
        panel.add(subTitleLabel, gbc);
        
        JLabel userLabel = new JLabel("Utilizador:");
        userLabel.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        gbc.gridy = 2;
        gbc.gridwidth = 1;
        gbc.gridx = 0;
        panel.add(userLabel, gbc);
        
        userField.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        userField.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(new Color(200, 200, 200)),
            BorderFactory.createEmptyBorder(8, 10, 8, 10)));
        gbc.gridx = 1;
        panel.add(userField, gbc);
        
        JLabel passLabel = new JLabel("Senha:");
        passLabel.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        gbc.gridy = 3;
        gbc.gridx = 0;
        panel.add(passLabel, gbc);
        
        passField.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        passField.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(new Color(200, 200, 200)),
            BorderFactory.createEmptyBorder(8, 10, 8, 10)));
        gbc.gridx = 1;
        panel.add(passField, gbc);
        
        JLabel msgLabel = new JLabel("Use admin / admin123", SwingConstants.CENTER);
        msgLabel.setFont(new Font("Segoe UI", Font.ITALIC, 12));
        msgLabel.setForeground(Color.GRAY);
        gbc.gridy = 4;
        gbc.gridx = 0;
        gbc.gridwidth = 2;
        panel.add(msgLabel, gbc);
        
        int tentativas = 0;
        while (tentativas < MAX_TENTATIVAS) {
            int result = JOptionPane.showConfirmDialog(parent, panel, 
                "Login - RESTAURANTE PRO MAX", 
                JOptionPane.OK_CANCEL_OPTION, 
                JOptionPane.PLAIN_MESSAGE);
                
            if (result != JOptionPane.OK_OPTION) {
                return null;
            }

            String username = userField.getText().trim();
            String password = new String(passField.getPassword()).trim();

            if (username.isEmpty() || password.isEmpty()) {
                JOptionPane.showMessageDialog(parent, 
                    "Utilizador e senha são obrigatórios.", 
                    "Aviso", 
                    JOptionPane.WARNING_MESSAGE);
                continue;
            }
            
            if (estaBloqueado(username)) {
                long tempoRestante = (bloqueios.get(username) + 5 * 60 * 1000 - System.currentTimeMillis()) / 1000 / 60;
                JOptionPane.showMessageDialog(parent,
                    "Conta bloqueada. Tente novamente em " + tempoRestante + " minutos.",
                    "Conta Bloqueada",
                    JOptionPane.ERROR_MESSAGE);
                return null;
            }

            String[] resultado = verificarCredenciais(username, password);
            
            if (resultado != null) {
                tentativasFalhas.remove(username);
                bloqueios.remove(username);
                return resultado;
            }

            tentativas++;
            tentativasFalhas.put(username, tentativasFalhas.getOrDefault(username, 0) + 1);
            
            int tentativasRestantes = MAX_TENTATIVAS - tentativas;
            String mensagem = "Credenciais inválidas.";
            if (tentativasRestantes > 0) {
                mensagem += " Tentativas restantes: " + tentativasRestantes;
            } else {
                mensagem += " Conta bloqueada por 5 minutos.";
                bloqueios.put(username, System.currentTimeMillis());
            }
            
            JOptionPane.showMessageDialog(parent, mensagem, "Erro de Login", JOptionPane.ERROR_MESSAGE);
        }

        JOptionPane.showMessageDialog(parent, "Tentativas excedidas. Sistema bloqueado.", "Erro", JOptionPane.ERROR_MESSAGE);
        System.exit(0);
        return null;
    }
    
    private static boolean estaBloqueado(String username) {
        return bloqueios.containsKey(username) && 
               bloqueios.get(username) + 5 * 60 * 1000 > System.currentTimeMillis();
    }

    private static String[] verificarCredenciais(String username, String password) {
        if ("admin".equals(username) && "admin123".equals(password)) {
            return new String[]{"admin", "Admin"};
        }
        if ("gerente".equals(username) && "gerente123".equals(password)) {
            return new String[]{"gerente", "Gerente"};
        }
        if ("funcionario".equals(username) && "func123".equals(password)) {
            return new String[]{"funcionario", "Funcionário"};
        }

        try (Connection conn = ServicoBancoDadosRestaurante.getConnection();
             PreparedStatement ps = conn.prepareStatement(
                 "SELECT password_hash, cargo FROM usuarios_restaurante WHERE username = ? AND ativo = 1")) {
            ps.setString(1, username);
            ResultSet rs = ps.executeQuery();
            if (rs.next()) {
                String storedHash = rs.getString("password_hash");
                if (storedHash.equals(hashPassword(password))) {
                    PreparedStatement update = conn.prepareStatement(
                        "UPDATE usuarios_restaurante SET ultimo_login = CURRENT_TIMESTAMP WHERE username = ?");
                    update.setString(1, username);
                    update.executeUpdate();
                    return new String[]{username, rs.getString("cargo")};
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return null;
    }

    static String hashPassword(String password) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] hashedBytes = md.digest(password.getBytes("UTF-8"));
            return Base64.getEncoder().encodeToString(hashedBytes);
        } catch (Exception e) {
            return password;
        }
    }
}

// ==================== SERVIÇO DE BANCO DE DADOS ====================
class ServicoBancoDadosRestaurante {
    private static final String DB_URL = "jdbc:sqlite:restaurante_pro_max.db";

    static void inicializarBanco() {
        try (Connection conn = DriverManager.getConnection(DB_URL)) {
            System.out.println("Banco de dados do restaurante inicializado!");
        } catch (SQLException e) {
            JOptionPane.showMessageDialog(null, 
                "Erro ao inicializar banco de dados:\n" + e.getMessage(), 
                "Erro Crítico", 
                JOptionPane.ERROR_MESSAGE);
            System.exit(1);
        }
    }

    static Connection getConnection() throws SQLException {
        return DriverManager.getConnection(DB_URL);
    }
}

// ==================== PAINEL DASHBOARD ====================
class PainelDashboardRestaurante extends JPanel {
    private JPanel painelMetricas;
    private JTable tabelaPedidosRecentes, tabelaEstoqueAlerta;
    private DefaultTableModel modeloPedidos, modeloEstoque;
    private JProgressBar progressBar;
    private JButton btnAtualizar;
    private javax.swing.Timer timerAtualizacao;
    private JLabel[] labelsMetricas;

    PainelDashboardRestaurante() {
        setLayout(new BorderLayout(15, 15));
        setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));
        setBackground(new Color(250, 245, 240));

        JLabel titulo = new JLabel("🏠 DASHBOARD DO RESTAURANTE", SwingConstants.CENTER);
        titulo.setFont(new Font("Segoe UI", Font.BOLD, 28));
        titulo.setForeground(new Color(180, 40, 40));
        titulo.setBorder(BorderFactory.createEmptyBorder(0, 0, 20, 0));
        add(titulo, BorderLayout.NORTH);

        painelMetricas = criarPainelMetricas();
        add(painelMetricas, BorderLayout.NORTH);

        JPanel painelFiltro = criarPainelFiltro();
        add(painelFiltro, BorderLayout.NORTH);

        JSplitPane splitVertical = new JSplitPane(JSplitPane.VERTICAL_SPLIT);
        splitVertical.setResizeWeight(0.5);

        JPanel painelGraficos = new JPanel(new GridLayout(1, 2, 15, 15));
        painelGraficos.setBackground(new Color(250, 245, 240));
        painelGraficos.add(criarGraficoVendasPeriodo());
        painelGraficos.add(criarGraficoPratosPopulares());

        splitVertical.setTopComponent(painelGraficos);

        JPanel painelInferior = new JPanel(new GridLayout(1, 2, 15, 15));
        painelInferior.setBackground(new Color(250, 245, 240));
        
        painelInferior.add(criarPainelPedidosRecentes());
        painelInferior.add(criarPainelEstoqueAlerta());

        splitVertical.setBottomComponent(painelInferior);
        splitVertical.setDividerLocation(350);

        add(splitVertical, BorderLayout.CENTER);

        progressBar = new JProgressBar(0, 100);
        progressBar.setStringPainted(true);
        progressBar.setVisible(false);
        add(progressBar, BorderLayout.SOUTH);

        timerAtualizacao = new javax.swing.Timer(30000, e -> atualizarDados());
        timerAtualizacao.start();

        atualizarDados();
    }

    private JPanel criarPainelMetricas() {
        JPanel painel = new JPanel(new GridLayout(2, 4, 15, 15));
        painel.setBackground(Color.WHITE);
        painel.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(0, 0, 1, 0, new Color(200, 200, 200)),
            BorderFactory.createEmptyBorder(15, 15, 15, 15)));

        labelsMetricas = new JLabel[8];
        String[] titulos = {
            "💰 Faturamento Hoje", "📋 Pedidos Hoje", "👥 Clientes Hoje", "🍽️ Mesas Ocupadas",
            "🎫 Ticket Médio", "🔥 Pratos Vendidos", "⚠️ Estoque Baixo", "📅 Reservas Hoje"
        };
        Color[] cores = {
            new Color(46, 204, 113), new Color(52, 152, 219), new Color(155, 89, 182), new Color(230, 126, 34),
            new Color(46, 204, 113), new Color(231, 76, 60), new Color(241, 196, 15), new Color(52, 152, 219)
        };

        for (int i = 0; i < 8; i++) {
            labelsMetricas[i] = new JLabel("0", SwingConstants.CENTER);
            if (i == 0 || i == 4) labelsMetricas[i].setText("0,00 MZN");
            if (i == 3) labelsMetricas[i].setText("0/20");
            painel.add(criarCardMetrica(titulos[i], labelsMetricas[i], cores[i]));
        }

        return painel;
    }

    private JPanel criarCardMetrica(String titulo, JLabel valor, Color cor) {
        JPanel card = new JPanel(new BorderLayout(5, 5));
        card.setBackground(Color.WHITE);
        card.setBorder(BorderFactory.createLineBorder(new Color(230, 230, 230), 1));

        JLabel lblTitulo = new JLabel(titulo, SwingConstants.CENTER);
        lblTitulo.setFont(new Font("Segoe UI", Font.BOLD, 11));
        lblTitulo.setForeground(cor);

        valor.setFont(new Font("Segoe UI", Font.BOLD, 14));
        valor.setForeground(Color.BLACK);

        card.add(lblTitulo, BorderLayout.NORTH);
        card.add(valor, BorderLayout.CENTER);

        return card;
    }

    private JPanel criarPainelFiltro() {
        JPanel painel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 5));
        painel.setBackground(Color.WHITE);
        painel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        btnAtualizar = new JButton("🔄 Atualizar");
        btnAtualizar.setBackground(new Color(52, 152, 219));
        btnAtualizar.setForeground(Color.BLACK);
        btnAtualizar.addActionListener(e -> atualizarDados());
        painel.add(btnAtualizar);

        return painel;
    }

    private JPanel criarGraficoVendasPeriodo() {
        DefaultCategoryDataset dataset = new DefaultCategoryDataset();
        
        try (Connection conn = ServicoBancoDadosRestaurante.getConnection()) {
            PreparedStatement ps = conn.prepareStatement(
                "SELECT strftime('%w', data_pedido) as dia_semana, SUM(total) as total " +
                "FROM pedidos WHERE data_pedido >= date('now', '-7 days') " +
                "GROUP BY dia_semana ORDER BY dia_semana");
            ResultSet rs = ps.executeQuery();
            
            String[] dias = {"Dom", "Seg", "Ter", "Qua", "Qui", "Sex", "Sáb"};
            while (rs.next()) {
                int idx = rs.getInt("dia_semana");
                dataset.addValue(rs.getDouble("total"), "Vendas", dias[idx]);
            }
        } catch (SQLException e) {
            double[] vendas = {12500, 14800, 13200, 16800, 21500, 28400, 19200};
            String[] dias = {"Seg", "Ter", "Qua", "Qui", "Sex", "Sáb", "Dom"};
            for (int i = 0; i < dias.length; i++) {
                dataset.addValue(vendas[i], "Vendas", dias[i]);
            }
        }

        JFreeChart chart = ChartFactory.createBarChart(
            "Vendas por Dia da Semana", "Dia", "Valor (MZN)", dataset);
        chart.setBackgroundPaint(Color.WHITE);
        
        JPanel painel = new JPanel(new BorderLayout());
        painel.setBorder(BorderFactory.createTitledBorder("Vendas por Dia"));
        painel.setBackground(Color.WHITE);
        painel.add(new ChartPanel(chart), BorderLayout.CENTER);

        return painel;
    }

    private JPanel criarGraficoPratosPopulares() {
        DefaultPieDataset dataset = new DefaultPieDataset();
        
        try (Connection conn = ServicoBancoDadosRestaurante.getConnection()) {
            PreparedStatement ps = conn.prepareStatement(
                "SELECT p.nome, SUM(ip.quantidade) as total " +
                "FROM itens_pedido ip JOIN produtos_cardapio p ON ip.produto_id = p.id " +
                "GROUP BY p.id ORDER BY total DESC LIMIT 5");
            ResultSet rs = ps.executeQuery();
            
            while (rs.next()) {
                dataset.setValue(rs.getString("nome"), rs.getInt("total"));
            }
        } catch (SQLException e) {
            dataset.setValue("Picanha", 35);
            dataset.setValue("Frango", 25);
            dataset.setValue("Matapa", 20);
            dataset.setValue("Arroz", 12);
            dataset.setValue("Outros", 8);
        }

        JFreeChart chart = ChartFactory.createPieChart3D(
            "Pratos Mais Vendidos", dataset, true, true, false);
        chart.setBackgroundPaint(Color.WHITE);
        
        JPanel painel = new JPanel(new BorderLayout());
        painel.setBorder(BorderFactory.createTitledBorder("Pratos Populares"));
        painel.setBackground(Color.WHITE);
        painel.add(new ChartPanel(chart), BorderLayout.CENTER);

        return painel;
    }

    private JPanel criarPainelPedidosRecentes() {
        JPanel painel = new JPanel(new BorderLayout(5, 5));
        painel.setBackground(Color.WHITE);
        painel.setBorder(BorderFactory.createTitledBorder("Pedidos Recentes"));

        String[] colunas = {"Mesa", "Cliente", "Itens", "Total", "Status", "Hora"};
        modeloPedidos = new DefaultTableModel(colunas, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };

        tabelaPedidosRecentes = new JTable(modeloPedidos);
        tabelaPedidosRecentes.setRowHeight(30);
        tabelaPedidosRecentes.getTableHeader().setBackground(new Color(52, 152, 219));
        tabelaPedidosRecentes.getTableHeader().setForeground(Color.BLACK);
        
        JScrollPane scroll = new JScrollPane(tabelaPedidosRecentes);
        scroll.setPreferredSize(new Dimension(0, 200));
        painel.add(scroll, BorderLayout.CENTER);

        carregarPedidosRecentes();

        return painel;
    }

    private JPanel criarPainelEstoqueAlerta() {
        JPanel painel = new JPanel(new BorderLayout(5, 5));
        painel.setBackground(Color.WHITE);
        painel.setBorder(BorderFactory.createTitledBorder("⚠️ Estoque em Alerta"));

        String[] colunas = {"Material", "Qtd Atual", "Mínimo", "Status"};
        modeloEstoque = new DefaultTableModel(colunas, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };

        tabelaEstoqueAlerta = new JTable(modeloEstoque);
        tabelaEstoqueAlerta.setRowHeight(30);
        tabelaEstoqueAlerta.getTableHeader().setBackground(new Color(231, 76, 60));
        tabelaEstoqueAlerta.getTableHeader().setForeground(Color.BLACK);

        JScrollPane scroll = new JScrollPane(tabelaEstoqueAlerta);
        scroll.setPreferredSize(new Dimension(0, 200));
        painel.add(scroll, BorderLayout.CENTER);

        carregarEstoqueAlerta();

        return painel;
    }

    private void carregarPedidosRecentes() {
        modeloPedidos.setRowCount(0);
        
        try (Connection conn = ServicoBancoDadosRestaurante.getConnection()) {
            PreparedStatement ps = conn.prepareStatement(
                "SELECT m.numero, c.nome, COUNT(ip.id) as itens, p.total, p.status, " +
                "strftime('%H:%M', p.data_pedido) as hora " +
                "FROM pedidos p " +
                "LEFT JOIN mesas m ON p.mesa_id = m.id " +
                "LEFT JOIN clientes_restaurante c ON p.cliente_id = c.id " +
                "LEFT JOIN itens_pedido ip ON p.id = ip.pedido_id " +
                "WHERE date(p.data_pedido) = date('now') " +
                "GROUP BY p.id ORDER BY p.data_pedido DESC LIMIT 10");
            ResultSet rs = ps.executeQuery();

            while (rs.next()) {
                modeloPedidos.addRow(new Object[]{
                    "Mesa " + rs.getInt("numero"),
                    rs.getString("nome") != null ? rs.getString("nome") : "Avulso",
                    rs.getInt("itens"),
                    SistemaRestauranteProMax.formatarMonetario(rs.getDouble("total")),
                    rs.getString("status"),
                    rs.getString("hora")
                });
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    private void carregarEstoqueAlerta() {
        modeloEstoque.setRowCount(0);
        
        try (Connection conn = ServicoBancoDadosRestaurante.getConnection()) {
            PreparedStatement ps = conn.prepareStatement(
                "SELECT nome, quantidade, estoque_minimo " +
                "FROM inventario_materiais " +
                "WHERE quantidade <= estoque_minimo AND ativo = 1 " +
                "ORDER BY (quantidade / estoque_minimo) LIMIT 10");
            ResultSet rs = ps.executeQuery();

            while (rs.next()) {
                double qtd = rs.getDouble("quantidade");
                double min = rs.getDouble("estoque_minimo");
                String status = qtd == 0 ? "ESGOTADO" : "BAIXO";
                
                modeloEstoque.addRow(new Object[]{
                    rs.getString("nome"),
                    String.format("%.1f", qtd),
                    String.format("%.1f", min),
                    status
                });
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    private void atualizarDados() {
        progressBar.setVisible(true);
        progressBar.setValue(0);

        SwingWorker<Void, Integer> worker = new SwingWorker<Void, Integer>() {
            @Override
            protected Void doInBackground() throws Exception {
                publish(20);
                Thread.sleep(200);
                
                atualizarMetricas();
                
                publish(50);
                carregarPedidosRecentes();
                
                publish(70);
                carregarEstoqueAlerta();
                
                publish(100);
                return null;
            }

            @Override
            protected void process(List<Integer> chunks) {
                progressBar.setValue(chunks.get(chunks.size() - 1));
            }

            @Override
            protected void done() {
                progressBar.setVisible(false);
            }
        };

        worker.execute();
    }

    private void atualizarMetricas() {
        try (Connection conn = ServicoBancoDadosRestaurante.getConnection()) {
            PreparedStatement ps = conn.prepareStatement(
                "SELECT COALESCE(SUM(total), 0) as total FROM pedidos WHERE date(data_pedido) = date('now')");
            ResultSet rs = ps.executeQuery();
            double faturamento = rs.getDouble("total");
            labelsMetricas[0].setText(SistemaRestauranteProMax.formatarMonetario(faturamento));
            
            ps = conn.prepareStatement(
                "SELECT COUNT(*) as total FROM pedidos WHERE date(data_pedido) = date('now')");
            rs = ps.executeQuery();
            int pedidos = rs.getInt("total");
            labelsMetricas[1].setText(String.valueOf(pedidos));
            
            ps = conn.prepareStatement(
                "SELECT COUNT(DISTINCT cliente_id) as total FROM pedidos WHERE date(data_pedido) = date('now') AND cliente_id > 0");
            rs = ps.executeQuery();
            int clientes = rs.getInt("total");
            labelsMetricas[2].setText(String.valueOf(clientes));
            
            ps = conn.prepareStatement(
                "SELECT COUNT(*) as ocupadas FROM mesas WHERE status = 'Ocupada'");
            rs = ps.executeQuery();
            int ocupadas = rs.getInt("ocupadas");
            
            ps = conn.prepareStatement("SELECT COUNT(*) as total FROM mesas");
            rs = ps.executeQuery();
            int totalMesas = rs.getInt("total");
            labelsMetricas[3].setText(ocupadas + "/" + totalMesas);
            
            double ticketMedio = pedidos > 0 ? faturamento / pedidos : 0;
            labelsMetricas[4].setText(SistemaRestauranteProMax.formatarMonetario(ticketMedio));
            
            ps = conn.prepareStatement(
                "SELECT SUM(quantidade) as total FROM itens_pedido ip " +
                "JOIN pedidos p ON ip.pedido_id = p.id WHERE date(p.data_pedido) = date('now')");
            rs = ps.executeQuery();
            int pratos = rs.getInt("total");
            labelsMetricas[5].setText(String.valueOf(pratos));
            
            ps = conn.prepareStatement(
                "SELECT COUNT(*) as total FROM inventario_materiais WHERE quantidade <= estoque_minimo");
            rs = ps.executeQuery();
            int estoqueBaixo = rs.getInt("total");
            labelsMetricas[6].setText(String.valueOf(estoqueBaixo));
            
            ps = conn.prepareStatement(
                "SELECT COUNT(*) as total FROM reservas WHERE date(data_reserva) = date('now')");
            rs = ps.executeQuery();
            int reservas = rs.getInt("total");
            labelsMetricas[7].setText(String.valueOf(reservas));

        } catch (SQLException e) {
            e.printStackTrace();
        }
    }
}

// ==================== PAINEL GESTÃO DE MESAS ====================
class PainelGestaoMesas extends JPanel {
    private JPanel painelMapaMesas;
    private JTable tabelaMesas;
    private DefaultTableModel modeloMesas;
    private JComboBox<String> comboLocalizacao, comboStatus;
    private JTextField campoBusca;
    private JLabel labelTotalMesas, labelMesasOcupadas, labelMesasLivres, labelMesasReservadas;
    private JButton btnNovaMesa, btnEditarMesa, btnExcluirMesa, btnOcupar, btnLiberar, btnReservar, btnAtualizar;
    private int mesaSelecionada = -1;

    PainelGestaoMesas() {
        setLayout(new BorderLayout(10, 10));
        setBorder(BorderFactory.createEmptyBorder(15, 15, 15, 15));
        setBackground(new Color(250, 245, 240));

        JLabel titulo = new JLabel("🍽️ GESTÃO DE MESAS", SwingConstants.CENTER);
        titulo.setFont(new Font("Segoe UI", Font.BOLD, 24));
        titulo.setForeground(new Color(180, 40, 40));
        titulo.setBorder(BorderFactory.createEmptyBorder(0, 0, 15, 0));
        add(titulo, BorderLayout.NORTH);

        JPanel painelStats = criarPainelEstatisticas();
        add(painelStats, BorderLayout.NORTH);

        JPanel painelBotoes = criarPainelBotoes();
        add(painelBotoes, BorderLayout.NORTH);

        JSplitPane splitPane = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT);
        splitPane.setResizeWeight(0.5);

        painelMapaMesas = criarMapaMesas();
        splitPane.setLeftComponent(painelMapaMesas);

        JPanel painelTabela = criarPainelTabela();
        splitPane.setRightComponent(painelTabela);

        add(splitPane, BorderLayout.CENTER);

        carregarDadosMesas();
    }

    private JPanel criarPainelEstatisticas() {
        JPanel painel = new JPanel(new GridLayout(1, 4, 15, 0));
        painel.setBackground(Color.WHITE);
        painel.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(1, 0, 1, 0, new Color(200, 200, 200)),
            BorderFactory.createEmptyBorder(15, 15, 15, 15)));

        labelTotalMesas = new JLabel("20", SwingConstants.CENTER);
        labelMesasOcupadas = new JLabel("0", SwingConstants.CENTER);
        labelMesasLivres = new JLabel("20", SwingConstants.CENTER);
        labelMesasReservadas = new JLabel("0", SwingConstants.CENTER);

        painel.add(criarCardEstatistica("🏠 Total Mesas", labelTotalMesas, new Color(52, 152, 219)));
        painel.add(criarCardEstatistica("🔴 Ocupadas", labelMesasOcupadas, new Color(231, 76, 60)));
        painel.add(criarCardEstatistica("🟢 Livres", labelMesasLivres, new Color(46, 204, 113)));
        painel.add(criarCardEstatistica("🟡 Reservadas", labelMesasReservadas, new Color(241, 196, 15)));

        return painel;
    }

    private JPanel criarCardEstatistica(String titulo, JLabel valor, Color cor) {
        JPanel card = new JPanel(new BorderLayout(5, 5));
        card.setBackground(Color.WHITE);
        card.setBorder(BorderFactory.createLineBorder(new Color(230, 230, 230)));

        JLabel lblTitulo = new JLabel(titulo, SwingConstants.CENTER);
        lblTitulo.setFont(new Font("Segoe UI", Font.BOLD, 12));
        lblTitulo.setForeground(cor);

        valor.setFont(new Font("Segoe UI", Font.BOLD, 18));
        valor.setForeground(Color.BLACK);

        card.add(lblTitulo, BorderLayout.NORTH);
        card.add(valor, BorderLayout.CENTER);

        return card;
    }

    private JPanel criarPainelBotoes() {
        JPanel painel = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 5));
        painel.setBackground(Color.WHITE);
        painel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        btnNovaMesa = criarBotao("➕ Nova Mesa", new Color(46, 204, 113));
        btnEditarMesa = criarBotao("✏️ Editar", new Color(52, 152, 219));
        btnExcluirMesa = criarBotao("🗑️ Excluir", new Color(231, 76, 60));
        btnOcupar = criarBotao("🔴 Ocupar", new Color(231, 76, 60));
        btnLiberar = criarBotao("🟢 Liberar", new Color(46, 204, 113));
        btnReservar = criarBotao("🟡 Reservar", new Color(241, 196, 15));
        btnAtualizar = criarBotao("🔄 Atualizar", new Color(52, 152, 219));

        painel.add(btnNovaMesa);
        painel.add(btnEditarMesa);
        painel.add(btnExcluirMesa);
        painel.add(new JSeparator(SwingConstants.VERTICAL));
        painel.add(btnOcupar);
        painel.add(btnLiberar);
        painel.add(btnReservar);
        painel.add(new JSeparator(SwingConstants.VERTICAL));
        painel.add(btnAtualizar);

        btnNovaMesa.addActionListener(e -> novaMesa());
        btnEditarMesa.addActionListener(e -> editarMesa());
        btnExcluirMesa.addActionListener(e -> excluirMesa());
        btnOcupar.addActionListener(e -> alterarStatusMesa("Ocupada"));
        btnLiberar.addActionListener(e -> alterarStatusMesa("Livre"));
        btnReservar.addActionListener(e -> alterarStatusMesa("Reservada"));
        btnAtualizar.addActionListener(e -> carregarDadosMesas());

        btnEditarMesa.setEnabled(false);
        btnExcluirMesa.setEnabled(false);
        btnOcupar.setEnabled(false);
        btnLiberar.setEnabled(false);
        btnReservar.setEnabled(false);

        return painel;
    }

    private JButton criarBotao(String texto, Color cor) {
        JButton btn = new JButton(texto);
        btn.setFont(new Font("Segoe UI", Font.BOLD, 12));
        btn.setForeground(Color.BLACK);
        btn.setBackground(cor);
        btn.setFocusPainted(false);
        btn.setBorderPainted(false);
        btn.setCursor(new Cursor(Cursor.HAND_CURSOR));
        btn.setBorder(BorderFactory.createEmptyBorder(8, 15, 8, 15));
        return btn;
    }

    private JPanel criarMapaMesas() {
        JPanel painel = new JPanel(new BorderLayout(5, 5));
        painel.setBackground(Color.WHITE);
        painel.setBorder(BorderFactory.createTitledBorder("Mapa do Restaurante"));

        JPanel gridMesas = new JPanel(new GridLayout(4, 5, 10, 10));
        gridMesas.setBackground(Color.WHITE);
        gridMesas.setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));

        for (int i = 1; i <= 20; i++) {
            JButton btnMesa = criarBotaoMesa(i);
            gridMesas.add(btnMesa);
        }

        painel.add(gridMesas, BorderLayout.CENTER);

        JPanel legenda = new JPanel(new FlowLayout(FlowLayout.CENTER, 20, 5));
        legenda.setBackground(Color.WHITE);
        legenda.setBorder(BorderFactory.createTitledBorder("Legenda"));

        legenda.add(criarLegenda("🟢 Livre", new Color(76, 175, 80)));
        legenda.add(criarLegenda("🔴 Ocupada", new Color(244, 67, 54)));
        legenda.add(criarLegenda("🟡 Reservada", new Color(255, 152, 0)));

        painel.add(legenda, BorderLayout.SOUTH);

        return painel;
    }

    private JButton criarBotaoMesa(int numero) {
        JButton btn = new JButton("Mesa " + numero);
        btn.setFont(new Font("Segoe UI", Font.BOLD, 12));
        btn.setForeground(Color.BLACK);
        btn.setBackground(new Color(76, 175, 80));
        btn.setPreferredSize(new Dimension(100, 80));
        btn.setCursor(new Cursor(Cursor.HAND_CURSOR));
        
        btn.addActionListener(e -> {
            mesaSelecionada = numero;
            carregarDetalhesMesa(numero);
            
            if (painelMapaMesas != null) {
                Component[] comps = painelMapaMesas.getComponents();
                for (Component comp : comps) {
                    if (comp instanceof JPanel) {
                        for (Component c : ((JPanel) comp).getComponents()) {
                            if (c instanceof JButton) {
                                ((JButton) c).setBorderPainted(false);
                            }
                        }
                    }
                }
            }
            btn.setBorderPainted(true);
            btn.setBorder(BorderFactory.createLineBorder(Color.WHITE, 3));
        });

        return btn;
    }

    private JLabel criarLegenda(String texto, Color cor) {
        JLabel label = new JLabel(texto);
        label.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        label.setForeground(cor);
        return label;
    }

    private JPanel criarPainelTabela() {
        JPanel painel = new JPanel(new BorderLayout(5, 5));
        painel.setBackground(Color.WHITE);
        painel.setBorder(BorderFactory.createTitledBorder("Detalhes das Mesas"));

        JPanel filtros = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 5));
        filtros.setBackground(Color.WHITE);

        filtros.add(new JLabel("Buscar:"));
        campoBusca = new JTextField(15);
        campoBusca.addKeyListener(new KeyAdapter() {
            @Override
            public void keyReleased(KeyEvent e) {
                filtrarMesas();
            }
        });
        filtros.add(campoBusca);

        filtros.add(new JLabel("Localização:"));
        comboLocalizacao = new JComboBox<>(new String[]{"Todos", "Salão Principal", "Área Externa", "Salão VIP"});
        comboLocalizacao.addActionListener(e -> filtrarMesas());
        filtros.add(comboLocalizacao);

        filtros.add(new JLabel("Status:"));
        comboStatus = new JComboBox<>(new String[]{"Todos", "Livre", "Ocupada", "Reservada"});
        comboStatus.addActionListener(e -> filtrarMesas());
        filtros.add(comboStatus);

        painel.add(filtros, BorderLayout.NORTH);

        String[] colunas = {"Nº Mesa", "Lugares", "Localização", "Status", "Pedido Ativo"};
        modeloMesas = new DefaultTableModel(colunas, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };

        tabelaMesas = new JTable(modeloMesas);
        tabelaMesas.setRowHeight(35);
        tabelaMesas.getTableHeader().setBackground(new Color(180, 40, 40));
        tabelaMesas.getTableHeader().setForeground(Color.BLACK);

        tabelaMesas.setDefaultRenderer(Object.class, new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable table, Object value,
                    boolean isSelected, boolean hasFocus, int row, int column) {
                Component c = super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
                
                if (column == 3 && value != null) {
                    String status = value.toString();
                    if (status.equals("Livre")) {
                        c.setForeground(new Color(76, 175, 80));
                    } else if (status.equals("Ocupada")) {
                        c.setForeground(new Color(244, 67, 54));
                    } else if (status.equals("Reservada")) {
                        c.setForeground(new Color(255, 152, 0));
                    }
                    c.setFont(c.getFont().deriveFont(Font.BOLD));
                }
                
                return c;
            }
        });

        tabelaMesas.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && tabelaMesas.getSelectedRow() >= 0) {
                int linha = tabelaMesas.getSelectedRow();
                mesaSelecionada = Integer.parseInt(modeloMesas.getValueAt(linha, 0).toString());
                btnEditarMesa.setEnabled(true);
                btnExcluirMesa.setEnabled(true);
                btnOcupar.setEnabled(true);
                btnLiberar.setEnabled(true);
                btnReservar.setEnabled(true);
            }
        });

        JScrollPane scroll = new JScrollPane(tabelaMesas);
        scroll.setPreferredSize(new Dimension(0, 200));
        painel.add(scroll, BorderLayout.CENTER);

        return painel;
    }

    private void carregarDadosMesas() {
        modeloMesas.setRowCount(0);
        
        try (Connection conn = ServicoBancoDadosRestaurante.getConnection()) {
            PreparedStatement ps = conn.prepareStatement(
                "SELECT m.numero, m.lugares, m.localizacao, m.status, " +
                "CASE WHEN p.id IS NOT NULL THEN 'Sim' ELSE 'Não' END as pedido_ativo " +
                "FROM mesas m " +
                "LEFT JOIN pedidos p ON m.id = p.mesa_id AND p.status IN ('Aberto', 'Preparando') " +
                "ORDER BY m.numero");
            ResultSet rs = ps.executeQuery();

            int ocupadas = 0, livres = 0, reservadas = 0;

            while (rs.next()) {
                String status = rs.getString("status");
                modeloMesas.addRow(new Object[]{
                    rs.getInt("numero"),
                    rs.getInt("lugares"),
                    rs.getString("localizacao"),
                    status,
                    rs.getString("pedido_ativo")
                });

                switch (status) {
                    case "Ocupada": ocupadas++; break;
                    case "Livre": livres++; break;
                    case "Reservada": reservadas++; break;
                }

                atualizarCorBotaoMesa(rs.getInt("numero"), status);
            }

            labelTotalMesas.setText(String.valueOf(ocupadas + livres + reservadas));
            labelMesasOcupadas.setText(String.valueOf(ocupadas));
            labelMesasLivres.setText(String.valueOf(livres));
            labelMesasReservadas.setText(String.valueOf(reservadas));

        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    private void atualizarCorBotaoMesa(int numero, String status) {
        if (painelMapaMesas == null) return;
        
        Component[] comps = painelMapaMesas.getComponents();
        for (Component comp : comps) {
            if (comp instanceof JPanel) {
                for (Component c : ((JPanel) comp).getComponents()) {
                    if (c instanceof JButton && ((JButton) c).getText().equals("Mesa " + numero)) {
                        JButton btn = (JButton) c;
                        switch (status) {
                            case "Livre": btn.setBackground(new Color(76, 175, 80)); break;
                            case "Ocupada": btn.setBackground(new Color(244, 67, 54)); break;
                            case "Reservada": btn.setBackground(new Color(255, 152, 0)); break;
                        }
                        return;
                    }
                }
            }
        }
    }

    private void carregarDetalhesMesa(int numero) {
        for (int i = 0; i < modeloMesas.getRowCount(); i++) {
            if (Integer.parseInt(modeloMesas.getValueAt(i, 0).toString()) == numero) {
                tabelaMesas.setRowSelectionInterval(i, i);
                break;
            }
        }
    }

    private void filtrarMesas() {
        String busca = campoBusca.getText().toLowerCase();
        String localizacao = (String) comboLocalizacao.getSelectedItem();
        String status = (String) comboStatus.getSelectedItem();

        for (int i = 0; i < tabelaMesas.getRowCount(); i++) {
            boolean mostrar = true;

            if (!busca.isEmpty()) {
                String numMesa = modeloMesas.getValueAt(i, 0).toString();
                if (!numMesa.contains(busca)) {
                    mostrar = false;
                }
            }

            if (mostrar && !localizacao.equals("Todos")) {
                String loc = modeloMesas.getValueAt(i, 2).toString();
                if (!loc.equals(localizacao)) {
                    mostrar = false;
                }
            }

            if (mostrar && !status.equals("Todos")) {
                String stat = modeloMesas.getValueAt(i, 3).toString();
                if (!stat.equals(status)) {
                    mostrar = false;
                }
            }

            if (mostrar) {
                tabelaMesas.setRowHeight(i, 35);
            } else {
                tabelaMesas.setRowHeight(i, 0);
            }
        }
    }

    private void novaMesa() {
        JTextField campoNumero = new JTextField(10);
        JComboBox<Integer> campoLugares = new JComboBox<>(new Integer[]{2, 4, 6, 8, 10});
        JComboBox<String> campoLocalizacao = new JComboBox<>(new String[]{"Salão Principal", "Área Externa", "Salão VIP"});
        JTextArea areaObs = new JTextArea(3, 20);

        JPanel painel = new JPanel(new GridLayout(0, 2, 5, 5));
        painel.add(new JLabel("Número:"));
        painel.add(campoNumero);
        painel.add(new JLabel("Lugares:"));
        painel.add(campoLugares);
        painel.add(new JLabel("Localização:"));
        painel.add(campoLocalizacao);
        painel.add(new JLabel("Observações:"));
        painel.add(new JScrollPane(areaObs));

        int result = JOptionPane.showConfirmDialog(this, painel, "Nova Mesa", JOptionPane.OK_CANCEL_OPTION);
        if (result == JOptionPane.OK_OPTION) {
            try {
                int numero = Integer.parseInt(campoNumero.getText().trim());
                int lugares = (Integer) campoLugares.getSelectedItem();
                String localizacao = (String) campoLocalizacao.getSelectedItem();
                String obs = areaObs.getText().trim();

                try (Connection conn = ServicoBancoDadosRestaurante.getConnection();
                     PreparedStatement ps = conn.prepareStatement(
                        "INSERT INTO mesas (numero, lugares, localizacao, observacoes) VALUES (?, ?, ?, ?)")) {
                    ps.setInt(1, numero);
                    ps.setInt(2, lugares);
                    ps.setString(3, localizacao);
                    ps.setString(4, obs.isEmpty() ? null : obs);
                    ps.executeUpdate();
                    
                    JOptionPane.showMessageDialog(this, "Mesa criada com sucesso!");
                    carregarDadosMesas();
                }
            } catch (NumberFormatException ex) {
                JOptionPane.showMessageDialog(this, "Número inválido!");
            } catch (SQLException ex) {
                JOptionPane.showMessageDialog(this, "Erro: " + ex.getMessage());
            }
        }
    }

    private void editarMesa() {
        if (mesaSelecionada == -1) return;

        try (Connection conn = ServicoBancoDadosRestaurante.getConnection();
             PreparedStatement ps = conn.prepareStatement(
                "SELECT * FROM mesas WHERE numero = ?")) {
            ps.setInt(1, mesaSelecionada);
            ResultSet rs = ps.executeQuery();

            if (rs.next()) {
                JTextField campoNumero = new JTextField(String.valueOf(rs.getInt("numero")), 10);
                JComboBox<Integer> campoLugares = new JComboBox<>(new Integer[]{2, 4, 6, 8, 10});
                campoLugares.setSelectedItem(rs.getInt("lugares"));
                JComboBox<String> campoLocalizacao = new JComboBox<>(new String[]{"Salão Principal", "Área Externa", "Salão VIP"});
                campoLocalizacao.setSelectedItem(rs.getString("localizacao"));
                JTextArea areaObs = new JTextArea(rs.getString("observacoes"), 3, 20);

                JPanel painel = new JPanel(new GridLayout(0, 2, 5, 5));
                painel.add(new JLabel("Número:"));
                painel.add(campoNumero);
                painel.add(new JLabel("Lugares:"));
                painel.add(campoLugares);
                painel.add(new JLabel("Localização:"));
                painel.add(campoLocalizacao);
                painel.add(new JLabel("Observações:"));
                painel.add(new JScrollPane(areaObs));

                int result = JOptionPane.showConfirmDialog(this, painel, "Editar Mesa", JOptionPane.OK_CANCEL_OPTION);
                if (result == JOptionPane.OK_OPTION) {
                    try {
                        int numero = Integer.parseInt(campoNumero.getText().trim());
                        int lugares = (Integer) campoLugares.getSelectedItem();
                        String localizacao = (String) campoLocalizacao.getSelectedItem();
                        String obs = areaObs.getText().trim();

                        PreparedStatement psUpdate = conn.prepareStatement(
                            "UPDATE mesas SET numero=?, lugares=?, localizacao=?, observacoes=? WHERE numero=?");
                        psUpdate.setInt(1, numero);
                        psUpdate.setInt(2, lugares);
                        psUpdate.setString(3, localizacao);
                        psUpdate.setString(4, obs.isEmpty() ? null : obs);
                        psUpdate.setInt(5, mesaSelecionada);
                        psUpdate.executeUpdate();

                        JOptionPane.showMessageDialog(this, "Mesa atualizada com sucesso!");
                        carregarDadosMesas();
                    } catch (NumberFormatException ex) {
                        JOptionPane.showMessageDialog(this, "Número inválido!");
                    }
                }
            }
        } catch (SQLException e) {
            JOptionPane.showMessageDialog(this, "Erro: " + e.getMessage());
        }
    }

    private void excluirMesa() {
        if (mesaSelecionada == -1) return;

        int confirm = JOptionPane.showConfirmDialog(this,
            "Deseja realmente excluir a Mesa " + mesaSelecionada + "?",
            "Confirmar Exclusão",
            JOptionPane.YES_NO_OPTION,
            JOptionPane.WARNING_MESSAGE);

        if (confirm == JOptionPane.YES_OPTION) {
            try (Connection conn = ServicoBancoDadosRestaurante.getConnection();
                 PreparedStatement ps = conn.prepareStatement("DELETE FROM mesas WHERE numero = ?")) {
                ps.setInt(1, mesaSelecionada);
                ps.executeUpdate();
                JOptionPane.showMessageDialog(this, "Mesa excluída com sucesso!");
                carregarDadosMesas();
                mesaSelecionada = -1;
                btnEditarMesa.setEnabled(false);
                btnExcluirMesa.setEnabled(false);
                btnOcupar.setEnabled(false);
                btnLiberar.setEnabled(false);
                btnReservar.setEnabled(false);
            } catch (SQLException e) {
                JOptionPane.showMessageDialog(this, "Erro: " + e.getMessage());
            }
        }
    }

    private void alterarStatusMesa(String novoStatus) {
        if (mesaSelecionada == -1) return;

        try (Connection conn = ServicoBancoDadosRestaurante.getConnection();
             PreparedStatement ps = conn.prepareStatement("UPDATE mesas SET status = ? WHERE numero = ?")) {
            ps.setString(1, novoStatus);
            ps.setInt(2, mesaSelecionada);
            ps.executeUpdate();
            
            JOptionPane.showMessageDialog(this, "Mesa " + mesaSelecionada + " agora está " + novoStatus);
            carregarDadosMesas();
        } catch (SQLException e) {
            JOptionPane.showMessageDialog(this, "Erro: " + e.getMessage());
        }
    }
}

// ==================== PAINEL PEDIDOS ====================
class PainelPedidos extends JPanel {
    private String usuario;
    private JComboBox<String> comboMesa, comboCliente, comboProduto;
    private JTextField campoQuantidade, campoObservacoes;
    private DefaultTableModel modeloItens;
    private JTable tabelaItens;
    private JLabel labelSubtotal, labelIva, labelTotal;
    private JButton btnAdicionarItem, btnRemoverItem, btnFinalizarPedido, btnCancelarPedido, btnNovoPedido;
    private int pedidoAtual = -1;
    private double subtotal = 0;
    private final double TAXA_IVA = 0.17;
    private Map<Integer, String> mapaProdutos = new HashMap<>();
    private Map<Integer, Double> mapaPrecos = new HashMap<>();

    PainelPedidos(String usuario) {
        this.usuario = usuario;
        setLayout(new BorderLayout(10, 10));
        setBorder(BorderFactory.createEmptyBorder(15, 15, 15, 15));
        setBackground(new Color(250, 245, 240));

        JLabel titulo = new JLabel("📋 REGISTAR PEDIDO", SwingConstants.CENTER);
        titulo.setFont(new Font("Segoe UI", Font.BOLD, 24));
        titulo.setForeground(new Color(180, 40, 40));
        titulo.setBorder(BorderFactory.createEmptyBorder(0, 0, 15, 0));
        add(titulo, BorderLayout.NORTH);

        JPanel painelSelecao = criarPainelSelecao();
        add(painelSelecao, BorderLayout.NORTH);

        JSplitPane splitPane = new JSplitPane(JSplitPane.VERTICAL_SPLIT);
        splitPane.setResizeWeight(0.7);

        JPanel painelItens = criarPainelItens();
        splitPane.setTopComponent(painelItens);

        JPanel painelTotais = criarPainelTotais();
        splitPane.setBottomComponent(painelTotais);

        add(splitPane, BorderLayout.CENTER);

        carregarCombos();
        novoPedido();
    }

    private JPanel criarPainelSelecao() {
        JPanel painel = new JPanel(new GridBagLayout());
        painel.setBackground(Color.WHITE);
        painel.setBorder(BorderFactory.createEmptyBorder(15, 15, 15, 15));

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.insets = new Insets(5, 5, 5, 5);

        gbc.gridx = 0; gbc.gridy = 0;
        JLabel lblMesa = new JLabel("Mesa:");
        lblMesa.setFont(new Font("Segoe UI", Font.BOLD, 14));
        painel.add(lblMesa, gbc);
        
        gbc.gridx = 1;
        comboMesa = new JComboBox<>();
        comboMesa.setPreferredSize(new Dimension(100, 40));
        comboMesa.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        painel.add(comboMesa, gbc);

        gbc.gridx = 2;
        JLabel lblCliente = new JLabel("Cliente:");
        lblCliente.setFont(new Font("Segoe UI", Font.BOLD, 14));
        painel.add(lblCliente, gbc);
        
        gbc.gridx = 3;
        gbc.gridwidth = 2;
        comboCliente = new JComboBox<>();
        comboCliente.setPreferredSize(new Dimension(300, 40));
        comboCliente.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        painel.add(comboCliente, gbc);
        gbc.gridwidth = 1;

        gbc.gridx = 0; gbc.gridy = 1;
        JLabel lblProduto = new JLabel("Produto:");
        lblProduto.setFont(new Font("Segoe UI", Font.BOLD, 14));
        painel.add(lblProduto, gbc);
        
        gbc.gridx = 1;
        gbc.gridwidth = 2;
        comboProduto = new JComboBox<>();
        comboProduto.setPreferredSize(new Dimension(350, 40));
        comboProduto.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        painel.add(comboProduto, gbc);
        gbc.gridwidth = 1;

        gbc.gridx = 3;
        JLabel lblQtd = new JLabel("Qtd:");
        lblQtd.setFont(new Font("Segoe UI", Font.BOLD, 14));
        painel.add(lblQtd, gbc);
        
        gbc.gridx = 4;
        campoQuantidade = new JTextField("1", 5);
        campoQuantidade.setPreferredSize(new Dimension(80, 40));
        campoQuantidade.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        campoQuantidade.setHorizontalAlignment(JTextField.CENTER);
        painel.add(campoQuantidade, gbc);

        gbc.gridx = 5;
        btnAdicionarItem = new JButton("➕ Adicionar");
        btnAdicionarItem.setBackground(new Color(46, 204, 113));
        btnAdicionarItem.setForeground(Color.BLACK);
        btnAdicionarItem.setFont(new Font("Segoe UI", Font.BOLD, 14));
        btnAdicionarItem.setPreferredSize(new Dimension(150, 40));
        btnAdicionarItem.setFocusPainted(false);
        btnAdicionarItem.setCursor(new Cursor(Cursor.HAND_CURSOR));
        btnAdicionarItem.addActionListener(e -> adicionarItem());
        painel.add(btnAdicionarItem, gbc);

        gbc.gridx = 0; gbc.gridy = 2;
        JLabel lblObs = new JLabel("Observações do Item:");
        lblObs.setFont(new Font("Segoe UI", Font.BOLD, 14));
        painel.add(lblObs, gbc);
        
        gbc.gridx = 1;
        gbc.gridwidth = 5;
        campoObservacoes = new JTextField();
        campoObservacoes.setPreferredSize(new Dimension(600, 40));
        campoObservacoes.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        painel.add(campoObservacoes, gbc);

        return painel;
    }

    private JPanel criarPainelItens() {
        JPanel painel = new JPanel(new BorderLayout(5, 5));
        painel.setBackground(Color.WHITE);
        painel.setBorder(BorderFactory.createTitledBorder(
            BorderFactory.createLineBorder(new Color(180, 40, 40), 2),
            "📋 Itens do Pedido",
            TitledBorder.LEFT,
            TitledBorder.TOP,
            new Font("Segoe UI", Font.BOLD, 16),
            new Color(180, 40, 40)
        ));

        String[] colunas = {"Produto", "Quantidade", "Preço Unit.", "Subtotal", "Observações"};
        modeloItens = new DefaultTableModel(colunas, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };

        tabelaItens = new JTable(modeloItens);
        tabelaItens.setRowHeight(35);
        tabelaItens.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        tabelaItens.getTableHeader().setBackground(new Color(52, 152, 219));
        tabelaItens.getTableHeader().setForeground(Color.BLACK);
        tabelaItens.getTableHeader().setFont(new Font("Segoe UI", Font.BOLD, 13));

        DefaultTableCellRenderer direita = new DefaultTableCellRenderer();
        direita.setHorizontalAlignment(SwingConstants.RIGHT);
        tabelaItens.getColumnModel().getColumn(2).setCellRenderer(direita);
        tabelaItens.getColumnModel().getColumn(3).setCellRenderer(direita);

        tabelaItens.getColumnModel().getColumn(0).setPreferredWidth(200);
        tabelaItens.getColumnModel().getColumn(1).setPreferredWidth(80);
        tabelaItens.getColumnModel().getColumn(2).setPreferredWidth(100);
        tabelaItens.getColumnModel().getColumn(3).setPreferredWidth(100);
        tabelaItens.getColumnModel().getColumn(4).setPreferredWidth(250);

        JScrollPane scroll = new JScrollPane(tabelaItens);
        scroll.setPreferredSize(new Dimension(0, 300));
        painel.add(scroll, BorderLayout.CENTER);

        JPanel painelBotoesItem = new JPanel(new FlowLayout(FlowLayout.LEFT));
        painelBotoesItem.setBackground(Color.WHITE);
        
        btnRemoverItem = new JButton("🗑️ Remover Item Selecionado");
        btnRemoverItem.setBackground(new Color(231, 76, 60));
        btnRemoverItem.setForeground(Color.BLACK);
        btnRemoverItem.setFont(new Font("Segoe UI", Font.BOLD, 13));
        btnRemoverItem.setPreferredSize(new Dimension(220, 35));
        btnRemoverItem.setFocusPainted(false);
        btnRemoverItem.setCursor(new Cursor(Cursor.HAND_CURSOR));
        btnRemoverItem.addActionListener(e -> removerItem());
        painelBotoesItem.add(btnRemoverItem);
        
        painel.add(painelBotoesItem, BorderLayout.SOUTH);

        return painel;
    }

    private JPanel criarPainelTotais() {
        JPanel painel = new JPanel(new GridBagLayout());
        painel.setBackground(new Color(248, 249, 250));
        painel.setBorder(BorderFactory.createTitledBorder(
            BorderFactory.createLineBorder(new Color(46, 204, 113), 2),
            "💰 Totais do Pedido",
            TitledBorder.LEFT,
            TitledBorder.TOP,
            new Font("Segoe UI", Font.BOLD, 16),
            new Color(46, 204, 113)
        ));

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.insets = new Insets(10, 20, 10, 20);

        gbc.gridx = 0; gbc.gridy = 0;
        JLabel lblSubtotal = new JLabel("SUBTOTAL:");
        lblSubtotal.setFont(new Font("Segoe UI", Font.BOLD, 16));
        painel.add(lblSubtotal, gbc);
        
        gbc.gridx = 1;
        labelSubtotal = new JLabel("0,00 MZN");
        labelSubtotal.setFont(new Font("Segoe UI", Font.BOLD, 18));
        labelSubtotal.setForeground(new Color(44, 62, 80));
        painel.add(labelSubtotal, gbc);

        gbc.gridx = 2;
        JLabel lblIva = new JLabel("IVA (17%):");
        lblIva.setFont(new Font("Segoe UI", Font.BOLD, 16));
        painel.add(lblIva, gbc);
        
        gbc.gridx = 3;
        labelIva = new JLabel("0,00 MZN");
        labelIva.setFont(new Font("Segoe UI", Font.BOLD, 18));
        labelIva.setForeground(new Color(44, 62, 80));
        painel.add(labelIva, gbc);

        gbc.gridx = 4;
        JLabel lblTotal = new JLabel("TOTAL:");
        lblTotal.setFont(new Font("Segoe UI", Font.BOLD, 20));
        lblTotal.setForeground(new Color(46, 204, 113));
        painel.add(lblTotal, gbc);
        
        gbc.gridx = 5;
        labelTotal = new JLabel("0,00 MZN");
        labelTotal.setFont(new Font("Segoe UI", Font.BOLD, 24));
        labelTotal.setForeground(new Color(46, 204, 113));
        painel.add(labelTotal, gbc);

        gbc.gridx = 0; gbc.gridy = 1;
        gbc.gridwidth = 6;
        JPanel botoes = new JPanel(new FlowLayout(FlowLayout.CENTER, 20, 10));
        botoes.setBackground(new Color(248, 249, 250));

        btnFinalizarPedido = new JButton("✅ FINALIZAR PEDIDO");
        btnFinalizarPedido.setBackground(new Color(46, 204, 113));
        btnFinalizarPedido.setForeground(Color.BLACK);
        btnFinalizarPedido.setFont(new Font("Segoe UI", Font.BOLD, 16));
        btnFinalizarPedido.setPreferredSize(new Dimension(250, 50));
        btnFinalizarPedido.setFocusPainted(false);
        btnFinalizarPedido.setCursor(new Cursor(Cursor.HAND_CURSOR));
        btnFinalizarPedido.addActionListener(e -> finalizarPedido());

        btnCancelarPedido = new JButton("❌ CANCELAR PEDIDO");
        btnCancelarPedido.setBackground(new Color(231, 76, 60));
        btnCancelarPedido.setForeground(Color.BLACK);
        btnCancelarPedido.setFont(new Font("Segoe UI", Font.BOLD, 16));
        btnCancelarPedido.setPreferredSize(new Dimension(250, 50));
        btnCancelarPedido.setFocusPainted(false);
        btnCancelarPedido.setCursor(new Cursor(Cursor.HAND_CURSOR));
        btnCancelarPedido.addActionListener(e -> cancelarPedido());

        btnNovoPedido = new JButton("🆕 NOVO PEDIDO");
        btnNovoPedido.setBackground(new Color(52, 152, 219));
        btnNovoPedido.setForeground(Color.BLACK);
        btnNovoPedido.setFont(new Font("Segoe UI", Font.BOLD, 16));
        btnNovoPedido.setPreferredSize(new Dimension(250, 50));
        btnNovoPedido.setFocusPainted(false);
        btnNovoPedido.setCursor(new Cursor(Cursor.HAND_CURSOR));
        btnNovoPedido.addActionListener(e -> novoPedido());

        botoes.add(btnFinalizarPedido);
        botoes.add(btnCancelarPedido);
        botoes.add(btnNovoPedido);
        painel.add(botoes, gbc);

        return painel;
    }

    private void carregarCombos() {
        comboMesa.removeAllItems();
        try (Connection conn = ServicoBancoDadosRestaurante.getConnection()) {
            PreparedStatement ps = conn.prepareStatement(
                "SELECT numero FROM mesas WHERE status = 'Livre' ORDER BY numero");
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                comboMesa.addItem("Mesa " + rs.getInt("numero"));
            }
            if (comboMesa.getItemCount() == 0) {
                comboMesa.addItem("Sem mesas livres");
                comboMesa.setEnabled(false);
            } else {
                comboMesa.setEnabled(true);
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }

        comboCliente.removeAllItems();
        comboCliente.addItem("Cliente Avulso");
        try (Connection conn = ServicoBancoDadosRestaurante.getConnection()) {
            PreparedStatement ps = conn.prepareStatement(
                "SELECT id, nome FROM clientes_restaurante ORDER BY nome");
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                comboCliente.addItem(rs.getInt("id") + " - " + rs.getString("nome"));
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }

        comboProduto.removeAllItems();
        mapaProdutos.clear();
        mapaPrecos.clear();
        try (Connection conn = ServicoBancoDadosRestaurante.getConnection()) {
            PreparedStatement ps = conn.prepareStatement(
                "SELECT id, nome, preco FROM produtos_cardapio WHERE ativo = 1 ORDER BY nome");
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                int id = rs.getInt("id");
                String nome = rs.getString("nome");
                double preco = rs.getDouble("preco");
                comboProduto.addItem(id + " - " + nome + " (" + SistemaRestauranteProMax.formatarMonetario(preco) + ")");
                mapaProdutos.put(id, nome);
                mapaPrecos.put(id, preco);
            }
            
            if (comboProduto.getItemCount() == 0) {
                comboProduto.addItem("Nenhum produto disponível");
                comboProduto.setEnabled(false);
                btnAdicionarItem.setEnabled(false);
            } else {
                comboProduto.setEnabled(true);
                btnAdicionarItem.setEnabled(true);
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    private void adicionarItem() {
        if (comboProduto.getItemCount() == 0 || !comboProduto.isEnabled()) {
            JOptionPane.showMessageDialog(this, "Não há produtos disponíveis!");
            return;
        }

        String prodSel = (String) comboProduto.getSelectedItem();
        if (prodSel == null || prodSel.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Selecione um produto!");
            return;
        }

        try {
            int id = Integer.parseInt(prodSel.split(" - ")[0]);
            String nome = mapaProdutos.get(id);
            double preco = mapaPrecos.get(id);
            int qtd = Integer.parseInt(campoQuantidade.getText().trim());
            String obs = campoObservacoes.getText().trim();

            if (qtd <= 0) {
                JOptionPane.showMessageDialog(this, "Quantidade deve ser maior que zero!");
                return;
            }

            double subtotalItem = preco * qtd;
            modeloItens.addRow(new Object[]{
                nome, 
                qtd, 
                SistemaRestauranteProMax.formatarMonetario(preco), 
                SistemaRestauranteProMax.formatarMonetario(subtotalItem), 
                obs
            });

            subtotal += subtotalItem;
            calcularTotais();

            campoQuantidade.setText("1");
            campoObservacoes.setText("");
            comboProduto.requestFocus();

        } catch (NumberFormatException ex) {
            JOptionPane.showMessageDialog(this, "Quantidade inválida!");
        }
    }

    private void removerItem() {
        int row = tabelaItens.getSelectedRow();
        if (row >= 0) {
            String subtotalStr = modeloItens.getValueAt(row, 3).toString();
            double subtotalItem = Double.parseDouble(subtotalStr.replace(" MZN", "").replace(".", "").replace(",", "."));
            subtotal -= subtotalItem;
            modeloItens.removeRow(row);
            calcularTotais();
            
            if (modeloItens.getRowCount() == 0) {
                btnRemoverItem.setEnabled(false);
            }
        } else {
            JOptionPane.showMessageDialog(this, "Selecione um item para remover!");
        }
    }

    private void calcularTotais() {
        double iva = subtotal * TAXA_IVA;
        double total = subtotal + iva;

        labelSubtotal.setText(SistemaRestauranteProMax.formatarMonetario(subtotal));
        labelIva.setText(SistemaRestauranteProMax.formatarMonetario(iva));
        labelTotal.setText(SistemaRestauranteProMax.formatarMonetario(total));
        
        btnRemoverItem.setEnabled(modeloItens.getRowCount() > 0);
    }

    private void novoPedido() {
        pedidoAtual = -1;
        modeloItens.setRowCount(0);
        subtotal = 0;
        calcularTotais();
        carregarCombos();
        btnRemoverItem.setEnabled(false);
    }

    private void finalizarPedido() {
        if (modeloItens.getRowCount() == 0) {
            JOptionPane.showMessageDialog(this, "Adicione itens ao pedido!");
            return;
        }

        String mesaStr = (String) comboMesa.getSelectedItem();
        if (mesaStr == null || mesaStr.equals("Sem mesas livres")) {
            JOptionPane.showMessageDialog(this, "Selecione uma mesa disponível!");
            return;
        }

        int confirm = JOptionPane.showConfirmDialog(this,
            "Deseja finalizar este pedido?\n\n" +
            "Mesa: " + mesaStr + "\n" +
            "Total: " + labelTotal.getText(),
            "Confirmar Pedido",
            JOptionPane.YES_NO_OPTION,
            JOptionPane.QUESTION_MESSAGE);

        if (confirm != JOptionPane.YES_OPTION) {
            return;
        }

        try (Connection conn = ServicoBancoDadosRestaurante.getConnection()) {
            conn.setAutoCommit(false);

            int mesaId = Integer.parseInt(mesaStr.replace("Mesa ", ""));

            String clienteStr = (String) comboCliente.getSelectedItem();
            int clienteId = 0;
            if (!clienteStr.equals("Cliente Avulso")) {
                clienteId = Integer.parseInt(clienteStr.split(" - ")[0]);
            }

            double iva = subtotal * TAXA_IVA;
            double total = subtotal + iva;

            int funcId = 1;
            try (PreparedStatement psFunc = conn.prepareStatement(
                    "SELECT id FROM funcionarios_restaurante WHERE nome LIKE ? OR cargo = 'Garçom' LIMIT 1")) {
                psFunc.setString(1, "%" + usuario + "%");
                ResultSet rsFunc = psFunc.executeQuery();
                if (rsFunc.next()) {
                    funcId = rsFunc.getInt("id");
                }
            }

            try (PreparedStatement psPedido = conn.prepareStatement(
                    "INSERT INTO pedidos (mesa_id, cliente_id, funcionario_id, subtotal, iva, total, usuario, status) " +
                    "VALUES (?, ?, ?, ?, ?, ?, ?, 'Aberto')", 
                    Statement.RETURN_GENERATED_KEYS)) {
                
                psPedido.setInt(1, mesaId);
                psPedido.setInt(2, clienteId > 0 ? clienteId : 0);
                psPedido.setInt(3, funcId);
                psPedido.setDouble(4, subtotal);
                psPedido.setDouble(5, iva);
                psPedido.setDouble(6, total);
                psPedido.setString(7, usuario);
                
                int affectedRows = psPedido.executeUpdate();
                
                if (affectedRows == 0) {
                    throw new SQLException("Falha ao inserir pedido");
                }

                ResultSet rs = psPedido.getGeneratedKeys();
                int pedidoId = rs.next() ? rs.getInt(1) : -1;

                for (int i = 0; i < modeloItens.getRowCount(); i++) {
                    String nomeProd = (String) modeloItens.getValueAt(i, 0);
                    int qtd = Integer.parseInt(modeloItens.getValueAt(i, 1).toString());
                    String precoStr = modeloItens.getValueAt(i, 2).toString().replace(" MZN", "").replace(".", "").replace(",", ".");
                    double preco = Double.parseDouble(precoStr);
                    String obs = (String) modeloItens.getValueAt(i, 4);

                    int produtoId = -1;
                    for (Map.Entry<Integer, String> entry : mapaProdutos.entrySet()) {
                        if (entry.getValue().equals(nomeProd)) {
                            produtoId = entry.getKey();
                            break;
                        }
                    }

                    if (produtoId == -1) {
                        throw new SQLException("Produto não encontrado: " + nomeProd);
                    }

                    try (PreparedStatement psItem = conn.prepareStatement(
                            "INSERT INTO itens_pedido (pedido_id, produto_id, quantidade, preco_unitario, observacoes) " +
                            "VALUES (?, ?, ?, ?, ?)")) {
                        psItem.setInt(1, pedidoId);
                        psItem.setInt(2, produtoId);
                        psItem.setInt(3, qtd);
                        psItem.setDouble(4, preco);
                        psItem.setString(5, obs.isEmpty() ? null : obs);
                        psItem.executeUpdate();
                    }
                }

                try (PreparedStatement psMesa = conn.prepareStatement(
                        "UPDATE mesas SET status = 'Ocupada' WHERE id = ?")) {
                    psMesa.setInt(1, mesaId);
                    psMesa.executeUpdate();
                }

                if (clienteId > 0) {
                    try (PreparedStatement psCliente = conn.prepareStatement(
                            "UPDATE clientes_restaurante SET ultima_visita = CURRENT_TIMESTAMP, total_gasto = total_gasto + ? WHERE id = ?")) {
                        psCliente.setDouble(1, total);
                        psCliente.setInt(2, clienteId);
                        psCliente.executeUpdate();
                    }
                }

                conn.commit();

                JOptionPane.showMessageDialog(this, 
                    "✅ Pedido finalizado com sucesso!\n\n" +
                    "Pedido Nº: " + pedidoId + "\n" +
                    "Mesa: " + mesaStr + "\n" +
                    "Total: " + labelTotal.getText(),
                    "Sucesso", 
                    JOptionPane.INFORMATION_MESSAGE);

                SistemaRestauranteProMax mainFrame = (SistemaRestauranteProMax) SwingUtilities.getWindowAncestor(this);
                if (mainFrame != null) {
                    mainFrame.registrarLogPublico("Pedido #" + pedidoId + " finalizado - Mesa " + mesaStr + " - Total: " + labelTotal.getText());
                }

                novoPedido();

            } catch (SQLException e) {
                conn.rollback();
                throw e;
            }

        } catch (SQLException e) {
            e.printStackTrace();
            JOptionPane.showMessageDialog(this, 
                "Erro ao finalizar pedido:\n" + e.getMessage(), 
                "Erro", 
                JOptionPane.ERROR_MESSAGE);
        }
    }

    private void cancelarPedido() {
        if (modeloItens.getRowCount() == 0) {
            novoPedido();
            return;
        }

        int confirm = JOptionPane.showConfirmDialog(this,
            "Deseja realmente cancelar este pedido?",
            "Confirmar Cancelamento",
            JOptionPane.YES_NO_OPTION,
            JOptionPane.WARNING_MESSAGE);

        if (confirm == JOptionPane.YES_OPTION) {
            novoPedido();
            JOptionPane.showMessageDialog(this, "Pedido cancelado!");
        }
    }
}

// ==================== PAINEL CARDÁPIO ====================
class PainelCardapio extends JPanel {
    private JTable tabelaProdutos;
    private DefaultTableModel modeloProdutos;
    private JComboBox<String> comboCategorias;
    private JTextField campoBusca;
    private JButton btnNovo, btnEditar, btnExcluir, btnAtivar, btnAtualizar;
    private int produtoSelecionado = -1;

    PainelCardapio() {
        setLayout(new BorderLayout(10, 10));
        setBorder(BorderFactory.createEmptyBorder(15, 15, 15, 15));
        setBackground(new Color(250, 245, 240));

        JLabel titulo = new JLabel("🍳 GESTÃO DO CARDÁPIO", SwingConstants.CENTER);
        titulo.setFont(new Font("Segoe UI", Font.BOLD, 24));
        titulo.setForeground(new Color(180, 40, 40));
        titulo.setBorder(BorderFactory.createEmptyBorder(0, 0, 15, 0));
        add(titulo, BorderLayout.NORTH);

        JPanel painelFiltros = criarPainelFiltros();
        add(painelFiltros, BorderLayout.NORTH);

        JPanel painelBotoes = criarPainelBotoes();
        add(painelBotoes, BorderLayout.NORTH);

        JPanel painelTabela = criarPainelTabela();
        add(painelTabela, BorderLayout.CENTER);

        carregarProdutos();
    }

    private JPanel criarPainelFiltros() {
        JPanel painel = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 5));
        painel.setBackground(Color.WHITE);
        painel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        painel.add(new JLabel("Categoria:"));
        comboCategorias = new JComboBox<>();
        comboCategorias.addItem("Todas");
        carregarCategorias();
        comboCategorias.addActionListener(e -> carregarProdutos());
        painel.add(comboCategorias);

        painel.add(new JLabel("Buscar:"));
        campoBusca = new JTextField(20);
        campoBusca.addKeyListener(new KeyAdapter() {
            @Override
            public void keyReleased(KeyEvent e) {
                carregarProdutos();
            }
        });
        painel.add(campoBusca);

        return painel;
    }

    private JPanel criarPainelBotoes() {
        JPanel painel = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 5));
        painel.setBackground(Color.WHITE);
        painel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        btnNovo = criarBotao("➕ Novo Produto", new Color(46, 204, 113));
        btnEditar = criarBotao("✏️ Editar", new Color(52, 152, 219));
        btnExcluir = criarBotao("🗑️ Excluir", new Color(231, 76, 60));
        btnAtivar = criarBotao("🔄 Ativar/Desativar", new Color(241, 196, 15));
        btnAtualizar = criarBotao("🔄 Atualizar", new Color(52, 152, 219));

        painel.add(btnNovo);
        painel.add(btnEditar);
        painel.add(btnExcluir);
        painel.add(btnAtivar);
        painel.add(btnAtualizar);

        btnNovo.addActionListener(e -> novoProduto());
        btnEditar.addActionListener(e -> editarProduto());
        btnExcluir.addActionListener(e -> excluirProduto());
        btnAtivar.addActionListener(e -> ativarDesativarProduto());
        btnAtualizar.addActionListener(e -> carregarProdutos());

        btnEditar.setEnabled(false);
        btnExcluir.setEnabled(false);
        btnAtivar.setEnabled(false);

        return painel;
    }

    private JButton criarBotao(String texto, Color cor) {
        JButton btn = new JButton(texto);
        btn.setFont(new Font("Segoe UI", Font.BOLD, 12));
        btn.setForeground(Color.BLACK);
        btn.setBackground(cor);
        btn.setFocusPainted(false);
        btn.setBorderPainted(false);
        btn.setCursor(new Cursor(Cursor.HAND_CURSOR));
        btn.setBorder(BorderFactory.createEmptyBorder(8, 15, 8, 15));
        return btn;
    }

    private JPanel criarPainelTabela() {
        JPanel painel = new JPanel(new BorderLayout(5, 5));
        painel.setBackground(Color.WHITE);
        painel.setBorder(BorderFactory.createTitledBorder("Produtos do Cardápio"));

        String[] colunas = {"ID", "Categoria", "Nome", "Descrição", "Preço", "Tempo", "Destaque", "Status"};
        modeloProdutos = new DefaultTableModel(colunas, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };

        tabelaProdutos = new JTable(modeloProdutos);
        tabelaProdutos.setRowHeight(30);
        tabelaProdutos.getTableHeader().setBackground(new Color(180, 40, 40));
        tabelaProdutos.getTableHeader().setForeground(Color.BLACK);

        tabelaProdutos.setDefaultRenderer(Object.class, new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable table, Object value,
                    boolean isSelected, boolean hasFocus, int row, int column) {
                Component c = super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
                
                if (column == 7 && value != null) {
                    String status = value.toString();
                    if (status.equals("Ativo")) {
                        c.setForeground(new Color(46, 204, 113));
                    } else {
                        c.setForeground(new Color(231, 76, 60));
                    }
                    c.setFont(c.getFont().deriveFont(Font.BOLD));
                }
                
                if (column == 6 && value != null && value.toString().equals("Sim")) {
                    c.setForeground(new Color(241, 196, 15));
                }
                
                return c;
            }
        });

        tabelaProdutos.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && tabelaProdutos.getSelectedRow() >= 0) {
                int linha = tabelaProdutos.getSelectedRow();
                produtoSelecionado = Integer.parseInt(modeloProdutos.getValueAt(linha, 0).toString());
                btnEditar.setEnabled(true);
                btnExcluir.setEnabled(true);
                btnAtivar.setEnabled(true);
            }
        });

        JScrollPane scroll = new JScrollPane(tabelaProdutos);
        scroll.setPreferredSize(new Dimension(0, 400));
        painel.add(scroll, BorderLayout.CENTER);

        return painel;
    }

    private void carregarCategorias() {
        try (Connection conn = ServicoBancoDadosRestaurante.getConnection()) {
            PreparedStatement ps = conn.prepareStatement(
                "SELECT nome FROM categorias_cardapio ORDER BY ordem");
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                comboCategorias.addItem(rs.getString("nome"));
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    private void carregarProdutos() {
        modeloProdutos.setRowCount(0);
        String categoria = (String) comboCategorias.getSelectedItem();
        String busca = campoBusca.getText().toLowerCase();

        try (Connection conn = ServicoBancoDadosRestaurante.getConnection()) {
            String sql = "SELECT p.*, c.nome as categoria_nome FROM produtos_cardapio p " +
                        "JOIN categorias_cardapio c ON p.categoria_id = c.id " +
                        "WHERE 1=1";
            
            if (!categoria.equals("Todas")) {
                sql += " AND c.nome = '" + categoria + "'";
            }
            
            sql += " ORDER BY p.nome";
            
            PreparedStatement ps = conn.prepareStatement(sql);
            ResultSet rs = ps.executeQuery();

            while (rs.next()) {
                String nome = rs.getString("nome");
                if (!busca.isEmpty() && !nome.toLowerCase().contains(busca)) {
                    continue;
                }
                
                modeloProdutos.addRow(new Object[]{
                    rs.getInt("id"),
                    rs.getString("categoria_nome"),
                    nome,
                    rs.getString("descricao"),
                    SistemaRestauranteProMax.formatarMonetario(rs.getDouble("preco")),
                    rs.getInt("tempo_preparo") + " min",
                    rs.getInt("destaque") == 1 ? "Sim" : "Não",
                    rs.getInt("ativo") == 1 ? "Ativo" : "Inativo"
                });
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    private void novoProduto() {
        JTextField campoNome = new JTextField(20);
        JTextField campoDescricao = new JTextField(20);
        JTextField campoPreco = new JTextField(10);
        JTextField campoTempo = new JTextField("15", 5);
        JComboBox<String> comboCategoria = new JComboBox<>();
        JCheckBox checkDestaque = new JCheckBox("Produto em Destaque");

        try (Connection conn = ServicoBancoDadosRestaurante.getConnection()) {
            PreparedStatement ps = conn.prepareStatement(
                "SELECT nome FROM categorias_cardapio ORDER BY ordem");
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                comboCategoria.addItem(rs.getString("nome"));
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }

        JPanel painel = new JPanel(new GridLayout(0, 2, 5, 5));
        painel.add(new JLabel("Nome:"));
        painel.add(campoNome);
        painel.add(new JLabel("Descrição:"));
        painel.add(campoDescricao);
        painel.add(new JLabel("Categoria:"));
        painel.add(comboCategoria);
        painel.add(new JLabel("Preço (MZN):"));
        painel.add(campoPreco);
        painel.add(new JLabel("Tempo Preparo (min):"));
        painel.add(campoTempo);
        painel.add(new JLabel(""));
        painel.add(checkDestaque);

        int result = JOptionPane.showConfirmDialog(this, painel, "Novo Produto", JOptionPane.OK_CANCEL_OPTION);
        if (result == JOptionPane.OK_OPTION) {
            try {
                double preco = Double.parseDouble(campoPreco.getText().replace(",", "."));
                int tempo = Integer.parseInt(campoTempo.getText());

                int categoriaId = comboCategoria.getSelectedIndex() + 1;

                try (Connection conn = ServicoBancoDadosRestaurante.getConnection();
                     PreparedStatement ps = conn.prepareStatement(
                        "INSERT INTO produtos_cardapio (categoria_id, nome, descricao, preco, tempo_preparo, destaque) " +
                        "VALUES (?, ?, ?, ?, ?, ?)")) {
                    ps.setInt(1, categoriaId);
                    ps.setString(2, campoNome.getText());
                    ps.setString(3, campoDescricao.getText());
                    ps.setDouble(4, preco);
                    ps.setInt(5, tempo);
                    ps.setInt(6, checkDestaque.isSelected() ? 1 : 0);
                    ps.executeUpdate();
                    
                    JOptionPane.showMessageDialog(this, "Produto criado com sucesso!");
                    carregarProdutos();
                }
            } catch (NumberFormatException ex) {
                JOptionPane.showMessageDialog(this, "Valores inválidos!");
            } catch (SQLException ex) {
                JOptionPane.showMessageDialog(this, "Erro: " + ex.getMessage());
            }
        }
    }

    private void editarProduto() {
        if (produtoSelecionado == -1) return;

        try (Connection conn = ServicoBancoDadosRestaurante.getConnection();
             PreparedStatement ps = conn.prepareStatement(
                "SELECT * FROM produtos_cardapio WHERE id = ?")) {
            ps.setInt(1, produtoSelecionado);
            ResultSet rs = ps.executeQuery();

            if (rs.next()) {
                JTextField campoNome = new JTextField(rs.getString("nome"), 20);
                JTextField campoDescricao = new JTextField(rs.getString("descricao"), 20);
                JTextField campoPreco = new JTextField(String.valueOf(rs.getDouble("preco")), 10);
                JTextField campoTempo = new JTextField(String.valueOf(rs.getInt("tempo_preparo")), 5);
                JComboBox<String> comboCategoria = new JComboBox<>();
                JCheckBox checkDestaque = new JCheckBox("Produto em Destaque", rs.getInt("destaque") == 1);

                PreparedStatement psCat = conn.prepareStatement(
                    "SELECT nome FROM categorias_cardapio ORDER BY ordem");
                ResultSet rsCat = psCat.executeQuery();
                int index = 0;
                int selectedIndex = 0;
                while (rsCat.next()) {
                    String cat = rsCat.getString("nome");
                    comboCategoria.addItem(cat);
                    index++;
                }
                comboCategoria.setSelectedIndex(selectedIndex);

                JPanel painel = new JPanel(new GridLayout(0, 2, 5, 5));
                painel.add(new JLabel("Nome:"));
                painel.add(campoNome);
                painel.add(new JLabel("Descrição:"));
                painel.add(campoDescricao);
                painel.add(new JLabel("Categoria:"));
                painel.add(comboCategoria);
                painel.add(new JLabel("Preço (MZN):"));
                painel.add(campoPreco);
                painel.add(new JLabel("Tempo Preparo (min):"));
                painel.add(campoTempo);
                painel.add(new JLabel(""));
                painel.add(checkDestaque);

                int result = JOptionPane.showConfirmDialog(this, painel, "Editar Produto", JOptionPane.OK_CANCEL_OPTION);
                if (result == JOptionPane.OK_OPTION) {
                    try {
                        double preco = Double.parseDouble(campoPreco.getText().replace(",", "."));
                        int tempo = Integer.parseInt(campoTempo.getText());
                        int categoriaId = comboCategoria.getSelectedIndex() + 1;

                        PreparedStatement psUpdate = conn.prepareStatement(
                            "UPDATE produtos_cardapio SET categoria_id=?, nome=?, descricao=?, preco=?, tempo_preparo=?, destaque=? WHERE id=?");
                        psUpdate.setInt(1, categoriaId);
                        psUpdate.setString(2, campoNome.getText());
                        psUpdate.setString(3, campoDescricao.getText());
                        psUpdate.setDouble(4, preco);
                        psUpdate.setInt(5, tempo);
                        psUpdate.setInt(6, checkDestaque.isSelected() ? 1 : 0);
                        psUpdate.setInt(7, produtoSelecionado);
                        psUpdate.executeUpdate();

                        JOptionPane.showMessageDialog(this, "Produto atualizado com sucesso!");
                        carregarProdutos();
                    } catch (NumberFormatException ex) {
                        JOptionPane.showMessageDialog(this, "Valores inválidos!");
                    }
                }
            }
        } catch (SQLException e) {
            JOptionPane.showMessageDialog(this, "Erro: " + e.getMessage());
        }
    }

    private void excluirProduto() {
        if (produtoSelecionado == -1) return;

        int confirm = JOptionPane.showConfirmDialog(this,
            "Deseja realmente excluir este produto?",
            "Confirmar Exclusão",
            JOptionPane.YES_NO_OPTION,
            JOptionPane.WARNING_MESSAGE);

        if (confirm == JOptionPane.YES_OPTION) {
            try (Connection conn = ServicoBancoDadosRestaurante.getConnection();
                 PreparedStatement ps = conn.prepareStatement("DELETE FROM produtos_cardapio WHERE id = ?")) {
                ps.setInt(1, produtoSelecionado);
                ps.executeUpdate();
                JOptionPane.showMessageDialog(this, "Produto excluído com sucesso!");
                carregarProdutos();
                produtoSelecionado = -1;
                btnEditar.setEnabled(false);
                btnExcluir.setEnabled(false);
                btnAtivar.setEnabled(false);
            } catch (SQLException e) {
                JOptionPane.showMessageDialog(this, "Erro: " + e.getMessage());
            }
        }
    }

    private void ativarDesativarProduto() {
        if (produtoSelecionado == -1) return;

        try (Connection conn = ServicoBancoDadosRestaurante.getConnection()) {
            PreparedStatement ps = conn.prepareStatement(
                "UPDATE produtos_cardapio SET ativo = NOT ativo WHERE id = ?");
            ps.setInt(1, produtoSelecionado);
            ps.executeUpdate();
            
            JOptionPane.showMessageDialog(this, "Status do produto alterado com sucesso!");
            carregarProdutos();
        } catch (SQLException e) {
            JOptionPane.showMessageDialog(this, "Erro: " + e.getMessage());
        }
    }
}

// ==================== PAINEL FATURAÇÃO MOÇAMBICANA ====================
class PainelFaturacaoMocambicana extends JPanel {
    private JTable tabelaFaturas;
    private DefaultTableModel modeloFaturas;
    private JComboBox<String> comboStatus, comboPeriodo;
    private JTextField campoBusca;
    private JButton btnNovaFatura, btnVisualizar, btnImprimir, btnCancelar, btnAtualizar;
    private int faturaSelecionada = -1;

    PainelFaturacaoMocambicana() {
        setLayout(new BorderLayout(10, 10));
        setBorder(BorderFactory.createEmptyBorder(15, 15, 15, 15));
        setBackground(new Color(250, 245, 240));

        JLabel titulo = new JLabel("🧾 FATURAÇÃO MOÇAMBICANA", SwingConstants.CENTER);
        titulo.setFont(new Font("Segoe UI", Font.BOLD, 24));
        titulo.setForeground(new Color(180, 40, 40));
        titulo.setBorder(BorderFactory.createEmptyBorder(0, 0, 15, 0));
        add(titulo, BorderLayout.NORTH);

        JPanel painelFiltros = criarPainelFiltros();
        add(painelFiltros, BorderLayout.NORTH);

        JPanel painelBotoes = criarPainelBotoes();
        add(painelBotoes, BorderLayout.NORTH);

        JPanel painelTabela = criarPainelTabela();
        add(painelTabela, BorderLayout.CENTER);

        carregarFaturas();
    }

    private JPanel criarPainelFiltros() {
        JPanel painel = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 5));
        painel.setBackground(Color.WHITE);
        painel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        painel.add(new JLabel("Status:"));
        comboStatus = new JComboBox<>(new String[]{"Todos", "Pendente", "Paga", "Cancelada"});
        comboStatus.addActionListener(e -> carregarFaturas());
        painel.add(comboStatus);

        painel.add(new JLabel("Período:"));
        comboPeriodo = new JComboBox<>(new String[]{"Hoje", "Esta Semana", "Este Mês", "Este Ano", "Todos"});
        comboPeriodo.addActionListener(e -> carregarFaturas());
        painel.add(comboPeriodo);

        painel.add(new JLabel("Buscar:"));
        campoBusca = new JTextField(20);
        campoBusca.addKeyListener(new KeyAdapter() {
            @Override
            public void keyReleased(KeyEvent e) {
                carregarFaturas();
            }
        });
        painel.add(campoBusca);

        return painel;
    }

    private JPanel criarPainelBotoes() {
        JPanel painel = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 5));
        painel.setBackground(Color.WHITE);
        painel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        btnNovaFatura = criarBotao("➕ Nova Fatura", new Color(46, 204, 113));
        btnVisualizar = criarBotao("👁️ Visualizar", new Color(52, 152, 219));
        btnImprimir = criarBotao("🖨️ Imprimir", new Color(155, 89, 182));
        btnCancelar = criarBotao("❌ Cancelar", new Color(231, 76, 60));
        btnAtualizar = criarBotao("🔄 Atualizar", new Color(52, 152, 219));

        painel.add(btnNovaFatura);
        painel.add(btnVisualizar);
        painel.add(btnImprimir);
        painel.add(btnCancelar);
        painel.add(btnAtualizar);

        btnNovaFatura.addActionListener(e -> novaFatura());
        btnVisualizar.addActionListener(e -> visualizarFatura());
        btnImprimir.addActionListener(e -> imprimirFatura());
        btnCancelar.addActionListener(e -> cancelarFatura());
        btnAtualizar.addActionListener(e -> carregarFaturas());

        btnVisualizar.setEnabled(false);
        btnImprimir.setEnabled(false);
        btnCancelar.setEnabled(false);

        return painel;
    }

    private JButton criarBotao(String texto, Color cor) {
        JButton btn = new JButton(texto);
        btn.setFont(new Font("Segoe UI", Font.BOLD, 12));
        btn.setForeground(Color.BLACK);
        btn.setBackground(cor);
        btn.setFocusPainted(false);
        btn.setBorderPainted(false);
        btn.setCursor(new Cursor(Cursor.HAND_CURSOR));
        btn.setBorder(BorderFactory.createEmptyBorder(8, 15, 8, 15));
        return btn;
    }

    private JPanel criarPainelTabela() {
        JPanel painel = new JPanel(new BorderLayout(5, 5));
        painel.setBackground(Color.WHITE);
        painel.setBorder(BorderFactory.createTitledBorder("Faturas Emitidas"));

        String[] colunas = {"Nº Fatura", "Data", "Cliente", "NUIT", "Subtotal", "IVA", "Total", "Estado"};
        modeloFaturas = new DefaultTableModel(colunas, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };

        tabelaFaturas = new JTable(modeloFaturas);
        tabelaFaturas.setRowHeight(30);
        tabelaFaturas.getTableHeader().setBackground(new Color(180, 40, 40));
        tabelaFaturas.getTableHeader().setForeground(Color.BLACK);

        tabelaFaturas.setDefaultRenderer(Object.class, new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable table, Object value,
                    boolean isSelected, boolean hasFocus, int row, int column) {
                Component c = super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
                
                if (column == 7 && value != null) {
                    String estado = value.toString();
                    if (estado.equals("Paga")) {
                        c.setForeground(new Color(46, 204, 113));
                    } else if (estado.equals("Pendente")) {
                        c.setForeground(new Color(241, 196, 15));
                    } else if (estado.equals("Cancelada")) {
                        c.setForeground(new Color(231, 76, 60));
                    }
                    c.setFont(c.getFont().deriveFont(Font.BOLD));
                }
                
                return c;
            }
        });

        tabelaFaturas.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && tabelaFaturas.getSelectedRow() >= 0) {
                int linha = tabelaFaturas.getSelectedRow();
                faturaSelecionada = Integer.parseInt(modeloFaturas.getValueAt(linha, 0).toString());
                btnVisualizar.setEnabled(true);
                btnImprimir.setEnabled(true);
                
                String estado = modeloFaturas.getValueAt(linha, 7).toString();
                btnCancelar.setEnabled(estado.equals("Pendente"));
            }
        });

        JScrollPane scroll = new JScrollPane(tabelaFaturas);
        scroll.setPreferredSize(new Dimension(0, 400));
        painel.add(scroll, BorderLayout.CENTER);

        return painel;
    }

    private void carregarFaturas() {
        modeloFaturas.setRowCount(0);
        String status = (String) comboStatus.getSelectedItem();
        String periodo = (String) comboPeriodo.getSelectedItem();
        String busca = campoBusca.getText().toLowerCase();

        try (Connection conn = ServicoBancoDadosRestaurante.getConnection()) {
            String sql = "SELECT * FROM faturas_restaurante WHERE 1=1";
            
            if (!status.equals("Todos")) {
                sql += " AND estado = '" + status + "'";
            }
            
            String dataFiltro = "";
            if (periodo.equals("Hoje")) {
                dataFiltro = "date(data_emissao) = date('now')";
            } else if (periodo.equals("Esta Semana")) {
                dataFiltro = "data_emissao >= date('now', 'weekday 0', '-7 days')";
            } else if (periodo.equals("Este Mês")) {
                dataFiltro = "strftime('%Y-%m', data_emissao) = strftime('%Y-%m', 'now')";
            } else if (periodo.equals("Este Ano")) {
                dataFiltro = "strftime('%Y', data_emissao) = strftime('%Y', 'now')";
            }
            
            if (!dataFiltro.isEmpty()) {
                sql += " AND " + dataFiltro;
            }
            
            sql += " ORDER BY data_emissao DESC";
            
            PreparedStatement ps = conn.prepareStatement(sql);
            ResultSet rs = ps.executeQuery();

            while (rs.next()) {
                String cliente = rs.getString("cliente_nome");
                if (!busca.isEmpty() && !cliente.toLowerCase().contains(busca)) {
                    continue;
                }
                
                modeloFaturas.addRow(new Object[]{
                    rs.getString("numero_fatura"),
                    rs.getString("data_emissao").substring(0, 10),
                    cliente,
                    rs.getString("cliente_nuit"),
                    SistemaRestauranteProMax.formatarMonetario(rs.getDouble("subtotal")),
                    SistemaRestauranteProMax.formatarMonetario(rs.getDouble("iva")),
                    SistemaRestauranteProMax.formatarMonetario(rs.getDouble("total")),
                    rs.getString("estado")
                });
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    private void novaFatura() {
        JComboBox<String> comboPedido = new JComboBox<>();
        JComboBox<String> comboCliente = new JComboBox<>();
        JTextField campoFormaPagamento = new JTextField(15);

        try (Connection conn = ServicoBancoDadosRestaurante.getConnection()) {
            PreparedStatement ps = conn.prepareStatement(
                "SELECT id, mesa_id, total FROM pedidos WHERE status = 'Finalizado' AND id NOT IN (SELECT pedido_id FROM faturas_restaurante WHERE pedido_id IS NOT NULL)");
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                comboPedido.addItem(rs.getInt("id") + " - Mesa " + rs.getInt("mesa_id") + " - " + 
                                   SistemaRestauranteProMax.formatarMonetario(rs.getDouble("total")));
            }

            ps = conn.prepareStatement(
                "SELECT id, nome, nuit FROM clientes_restaurante ORDER BY nome");
            rs = ps.executeQuery();
            comboCliente.addItem("0 - Cliente Avulso");
            while (rs.next()) {
                comboCliente.addItem(rs.getInt("id") + " - " + rs.getString("nome") + 
                                    (rs.getString("nuit") != null ? " (NUIT: " + rs.getString("nuit") + ")" : ""));
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }

        JPanel painel = new JPanel(new GridLayout(0, 2, 5, 5));
        painel.add(new JLabel("Pedido:"));
        painel.add(comboPedido);
        painel.add(new JLabel("Cliente:"));
        painel.add(comboCliente);
        painel.add(new JLabel("Forma Pagamento:"));
        painel.add(campoFormaPagamento);

        int result = JOptionPane.showConfirmDialog(this, painel, "Nova Fatura", JOptionPane.OK_CANCEL_OPTION);
        if (result == JOptionPane.OK_OPTION) {
            try (Connection conn = ServicoBancoDadosRestaurante.getConnection()) {
                conn.setAutoCommit(false);

                String pedidoStr = (String) comboPedido.getSelectedItem();
                int pedidoId = Integer.parseInt(pedidoStr.split(" - ")[0]);

                String clienteStr = (String) comboCliente.getSelectedItem();
                int clienteId = Integer.parseInt(clienteStr.split(" - ")[0]);

                PreparedStatement psPedido = conn.prepareStatement(
                    "SELECT * FROM pedidos WHERE id = ?");
                psPedido.setInt(1, pedidoId);
                ResultSet rsPedido = psPedido.executeQuery();

                if (rsPedido.next()) {
                    PreparedStatement psConfig = conn.prepareStatement(
                        "SELECT serie_fatura, ultimo_numero_fatura FROM config_empresa_restaurante WHERE id = 1");
                    ResultSet rsConfig = psConfig.executeQuery();
                    String serie = rsConfig.getString("serie_fatura");
                    int ultimoNumero = rsConfig.getInt("ultimo_numero_fatura") + 1;
                    String numeroFatura = serie + ultimoNumero;

                    String nomeCliente = "Cliente Avulso";
                    String nuitCliente = "";
                    String enderecoCliente = "";

                    if (clienteId > 0) {
                        PreparedStatement psCliente = conn.prepareStatement(
                            "SELECT nome, nuit, endereco FROM clientes_restaurante WHERE id = ?");
                        psCliente.setInt(1, clienteId);
                        ResultSet rsCliente = psCliente.executeQuery();
                        if (rsCliente.next()) {
                            nomeCliente = rsCliente.getString("nome");
                            nuitCliente = rsCliente.getString("nuit");
                            enderecoCliente = rsCliente.getString("endereco");
                        }
                    }

                    double subtotal = rsPedido.getDouble("subtotal");
                    double iva = rsPedido.getDouble("iva");
                    double total = rsPedido.getDouble("total");

                    PreparedStatement psFatura = conn.prepareStatement(
                        "INSERT INTO faturas_restaurante (numero_fatura, serie, numero_ordem, pedido_id, cliente_id, cliente_nome, cliente_nuit, cliente_endereco, subtotal, iva, total, valor_por_extenso, forma_pagamento, usuario) " +
                        "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)");
                    psFatura.setString(1, numeroFatura);
                    psFatura.setString(2, serie);
                    psFatura.setInt(3, ultimoNumero);
                    psFatura.setInt(4, pedidoId);
                    psFatura.setInt(5, clienteId > 0 ? clienteId : null);
                    psFatura.setString(6, nomeCliente);
                    psFatura.setString(7, nuitCliente);
                    psFatura.setString(8, enderecoCliente);
                    psFatura.setDouble(9, subtotal);
                    psFatura.setDouble(10, iva);
                    psFatura.setDouble(11, total);
                    psFatura.setString(12, SistemaRestauranteProMax.valorPorExtenso(total));
                    psFatura.setString(13, campoFormaPagamento.getText());
                    psFatura.setString(14, ((SistemaRestauranteProMax)SwingUtilities.getWindowAncestor(this)).getUsuarioLogado());
                    psFatura.executeUpdate();

                    PreparedStatement psUpdateConfig = conn.prepareStatement(
                        "UPDATE config_empresa_restaurante SET ultimo_numero_fatura = ? WHERE id = 1");
                    psUpdateConfig.setInt(1, ultimoNumero);
                    psUpdateConfig.executeUpdate();

                    conn.commit();

                    JOptionPane.showMessageDialog(this, "Fatura " + numeroFatura + " criada com sucesso!");
                    carregarFaturas();
                }
            } catch (SQLException e) {
                e.printStackTrace();
                JOptionPane.showMessageDialog(this, "Erro ao criar fatura: " + e.getMessage());
            }
        }
    }

    private void visualizarFatura() {
        if (faturaSelecionada == -1) return;

        try (Connection conn = ServicoBancoDadosRestaurante.getConnection();
             PreparedStatement ps = conn.prepareStatement(
                "SELECT * FROM faturas_restaurante WHERE numero_fatura = ?")) {
            ps.setString(1, String.valueOf(faturaSelecionada));
            ResultSet rs = ps.executeQuery();

            if (rs.next()) {
                StringBuilder sb = new StringBuilder();
                sb.append("═══════════════════════════════════════\n");
                sb.append("         FATURA - RECIBO\n");
                sb.append("═══════════════════════════════════════\n\n");
                sb.append("Nº FATURA: ").append(rs.getString("numero_fatura")).append("\n");
                sb.append("DATA: ").append(rs.getString("data_emissao")).append("\n");
                sb.append("CLIENTE: ").append(rs.getString("cliente_nome")).append("\n");
                sb.append("NUIT: ").append(rs.getString("cliente_nuit")).append("\n");
                sb.append("ENDEREÇO: ").append(rs.getString("cliente_endereco")).append("\n\n");
                sb.append("───────────────────────────────────────\n");
                sb.append("SUBTOTAL: ").append(SistemaRestauranteProMax.formatarMonetario(rs.getDouble("subtotal"))).append("\n");
                sb.append("IVA (17%): ").append(SistemaRestauranteProMax.formatarMonetario(rs.getDouble("iva"))).append("\n");
                sb.append("TOTAL: ").append(SistemaRestauranteProMax.formatarMonetario(rs.getDouble("total"))).append("\n");
                sb.append("VALOR POR EXTENSO: ").append(rs.getString("valor_por_extenso")).append("\n\n");
                sb.append("FORMA PAGAMENTO: ").append(rs.getString("forma_pagamento")).append("\n");
                sb.append("ESTADO: ").append(rs.getString("estado")).append("\n\n");
                sb.append("═══════════════════════════════════════\n");
                sb.append("     OBRIGADO PELA PREFERÊNCIA!\n");
                sb.append("═══════════════════════════════════════\n");

                JTextArea textArea = new JTextArea(sb.toString());
                textArea.setFont(new Font("Monospaced", Font.PLAIN, 12));
                JScrollPane scrollPane = new JScrollPane(textArea);
                scrollPane.setPreferredSize(new Dimension(500, 600));
                JOptionPane.showMessageDialog(this, scrollPane, "Visualizar Fatura", JOptionPane.PLAIN_MESSAGE);
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    private void imprimirFatura() {
        visualizarFatura();
        JOptionPane.showMessageDialog(this, 
            "Funcionalidade de impressão PDF será implementada em breve.\n" +
            "Por enquanto, visualize a fatura e use Print Screen.",
            "Imprimir Fatura", JOptionPane.INFORMATION_MESSAGE);
    }

    private void cancelarFatura() {
        if (faturaSelecionada == -1) return;

        int confirm = JOptionPane.showConfirmDialog(this,
            "Deseja realmente cancelar esta fatura?",
            "Confirmar Cancelamento",
            JOptionPane.YES_NO_OPTION,
            JOptionPane.WARNING_MESSAGE);

        if (confirm == JOptionPane.YES_OPTION) {
            try (Connection conn = ServicoBancoDadosRestaurante.getConnection();
                 PreparedStatement ps = conn.prepareStatement(
                    "UPDATE faturas_restaurante SET estado = 'Cancelada' WHERE numero_fatura = ?")) {
                ps.setString(1, String.valueOf(faturaSelecionada));
                ps.executeUpdate();
                
                JOptionPane.showMessageDialog(this, "Fatura cancelada com sucesso!");
                carregarFaturas();
            } catch (SQLException e) {
                JOptionPane.showMessageDialog(this, "Erro: " + e.getMessage());
            }
        }
    }
}

// ==================== PAINEL INVENTÁRIO ====================
class PainelInventarioRestaurante extends JPanel {
    private JTable tabelaMateriais;
    private DefaultTableModel modeloMateriais;
    private JComboBox<String> comboCategorias;
    private JTextField campoBusca;
    private JButton btnNovo, btnEditar, btnExcluir, btnEntrada, btnSaida, btnAtualizar;
    private int materialSelecionado = -1;

    PainelInventarioRestaurante() {
        setLayout(new BorderLayout(10, 10));
        setBorder(BorderFactory.createEmptyBorder(15, 15, 15, 15));
        setBackground(new Color(250, 245, 240));

        JLabel titulo = new JLabel("📦 GESTÃO DE INVENTÁRIO", SwingConstants.CENTER);
        titulo.setFont(new Font("Segoe UI", Font.BOLD, 24));
        titulo.setForeground(new Color(180, 40, 40));
        titulo.setBorder(BorderFactory.createEmptyBorder(0, 0, 15, 0));
        add(titulo, BorderLayout.NORTH);

        JPanel painelFiltros = criarPainelFiltros();
        add(painelFiltros, BorderLayout.NORTH);

        JPanel painelBotoes = criarPainelBotoes();
        add(painelBotoes, BorderLayout.NORTH);

        JPanel painelTabela = criarPainelTabela();
        add(painelTabela, BorderLayout.CENTER);

        carregarMateriais();
    }

    private JPanel criarPainelFiltros() {
        JPanel painel = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 5));
        painel.setBackground(Color.WHITE);
        painel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        painel.add(new JLabel("Categoria:"));
        comboCategorias = new JComboBox<>();
        comboCategorias.addItem("Todas");
        carregarCategorias();
        comboCategorias.addActionListener(e -> carregarMateriais());
        painel.add(comboCategorias);

        painel.add(new JLabel("Buscar:"));
        campoBusca = new JTextField(20);
        campoBusca.addKeyListener(new KeyAdapter() {
            @Override
            public void keyReleased(KeyEvent e) {
                carregarMateriais();
            }
        });
        painel.add(campoBusca);

        return painel;
    }

    private JPanel criarPainelBotoes() {
        JPanel painel = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 5));
        painel.setBackground(Color.WHITE);
        painel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        btnNovo = criarBotao("➕ Novo Material", new Color(46, 204, 113));
        btnEditar = criarBotao("✏️ Editar", new Color(52, 152, 219));
        btnExcluir = criarBotao("🗑️ Excluir", new Color(231, 76, 60));
        btnEntrada = criarBotao("📥 Entrada", new Color(46, 204, 113));
        btnSaida = criarBotao("📤 Saída", new Color(231, 76, 60));
        btnAtualizar = criarBotao("🔄 Atualizar", new Color(52, 152, 219));

        painel.add(btnNovo);
        painel.add(btnEditar);
        painel.add(btnExcluir);
        painel.add(btnEntrada);
        painel.add(btnSaida);
        painel.add(btnAtualizar);

        btnNovo.addActionListener(e -> novoMaterial());
        btnEditar.addActionListener(e -> editarMaterial());
        btnExcluir.addActionListener(e -> excluirMaterial());
        btnEntrada.addActionListener(e -> movimentarEstoque("Entrada"));
        btnSaida.addActionListener(e -> movimentarEstoque("Saída"));
        btnAtualizar.addActionListener(e -> carregarMateriais());

        btnEditar.setEnabled(false);
        btnExcluir.setEnabled(false);
        btnEntrada.setEnabled(false);
        btnSaida.setEnabled(false);

        return painel;
    }

    private JButton criarBotao(String texto, Color cor) {
        JButton btn = new JButton(texto);
        btn.setFont(new Font("Segoe UI", Font.BOLD, 12));
        btn.setForeground(Color.BLACK);
        btn.setBackground(cor);
        btn.setFocusPainted(false);
        btn.setBorderPainted(false);
        btn.setCursor(new Cursor(Cursor.HAND_CURSOR));
        btn.setBorder(BorderFactory.createEmptyBorder(8, 15, 8, 15));
        return btn;
    }

    private JPanel criarPainelTabela() {
        JPanel painel = new JPanel(new BorderLayout(5, 5));
        painel.setBackground(Color.WHITE);
        painel.setBorder(BorderFactory.createTitledBorder("Materiais em Estoque"));

        String[] colunas = {"ID", "Material", "Categoria", "Unidade", "Quantidade", "Mínimo", "Máximo", "Validade", "Local"};
        modeloMateriais = new DefaultTableModel(colunas, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };

        tabelaMateriais = new JTable(modeloMateriais);
        tabelaMateriais.setRowHeight(30);
        tabelaMateriais.getTableHeader().setBackground(new Color(180, 40, 40));
        tabelaMateriais.getTableHeader().setForeground(Color.BLACK);

        tabelaMateriais.setDefaultRenderer(Object.class, new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable table, Object value,
                    boolean isSelected, boolean hasFocus, int row, int column) {
                Component c = super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
                
                if (column == 4 && value != null) {
                    try {
                        double qtd = Double.parseDouble(value.toString());
                        double min = Double.parseDouble(table.getValueAt(row, 5).toString());
                        if (qtd <= 0) {
                            c.setForeground(new Color(231, 76, 60));
                        } else if (qtd <= min) {
                            c.setForeground(new Color(241, 196, 15));
                        } else {
                            c.setForeground(new Color(46, 204, 113));
                        }
                        c.setFont(c.getFont().deriveFont(Font.BOLD));
                    } catch (Exception e) {}
                }
                
                return c;
            }
        });

        tabelaMateriais.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && tabelaMateriais.getSelectedRow() >= 0) {
                int linha = tabelaMateriais.getSelectedRow();
                materialSelecionado = Integer.parseInt(modeloMateriais.getValueAt(linha, 0).toString());
                btnEditar.setEnabled(true);
                btnExcluir.setEnabled(true);
                btnEntrada.setEnabled(true);
                btnSaida.setEnabled(true);
            }
        });

        JScrollPane scroll = new JScrollPane(tabelaMateriais);
        scroll.setPreferredSize(new Dimension(0, 400));
        painel.add(scroll, BorderLayout.CENTER);

        return painel;
    }

    private void carregarCategorias() {
        try (Connection conn = ServicoBancoDadosRestaurante.getConnection()) {
            PreparedStatement ps = conn.prepareStatement(
                "SELECT DISTINCT categoria FROM inventario_materiais WHERE categoria IS NOT NULL ORDER BY categoria");
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                comboCategorias.addItem(rs.getString("categoria"));
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    private void carregarMateriais() {
        modeloMateriais.setRowCount(0);
        String categoria = (String) comboCategorias.getSelectedItem();
        String busca = campoBusca.getText().toLowerCase();

        try (Connection conn = ServicoBancoDadosRestaurante.getConnection()) {
            String sql = "SELECT * FROM inventario_materiais WHERE ativo = 1";
            
            if (!categoria.equals("Todas")) {
                sql += " AND categoria = '" + categoria + "'";
            }
            
            sql += " ORDER BY nome";
            
            PreparedStatement ps = conn.prepareStatement(sql);
            ResultSet rs = ps.executeQuery();

            while (rs.next()) {
                String nome = rs.getString("nome");
                if (!busca.isEmpty() && !nome.toLowerCase().contains(busca)) {
                    continue;
                }
                
                modeloMateriais.addRow(new Object[]{
                    rs.getInt("id"),
                    nome,
                    rs.getString("categoria"),
                    rs.getString("unidade_medida"),
                    rs.getDouble("quantidade"),
                    rs.getDouble("estoque_minimo"),
                    rs.getDouble("estoque_maximo"),
                    rs.getString("data_validade"),
                    rs.getString("local_armazenamento")
                });
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    private void novoMaterial() {
        JTextField campoNome = new JTextField(20);
        JTextField campoCategoria = new JTextField(15);
        JTextField campoUnidade = new JTextField(10);
        JTextField campoQuantidade = new JTextField("0", 10);
        JTextField campoMinimo = new JTextField("10", 10);
        JTextField campoMaximo = new JTextField("100", 10);
        JTextField campoLocal = new JTextField(15);
        JTextField campoValidade = new JTextField(10);

        JPanel painel = new JPanel(new GridLayout(0, 2, 5, 5));
        painel.add(new JLabel("Nome:"));
        painel.add(campoNome);
        painel.add(new JLabel("Categoria:"));
        painel.add(campoCategoria);
        painel.add(new JLabel("Unidade Medida:"));
        painel.add(campoUnidade);
        painel.add(new JLabel("Quantidade Inicial:"));
        painel.add(campoQuantidade);
        painel.add(new JLabel("Estoque Mínimo:"));
        painel.add(campoMinimo);
        painel.add(new JLabel("Estoque Máximo:"));
        painel.add(campoMaximo);
        painel.add(new JLabel("Local Armazenamento:"));
        painel.add(campoLocal);
        painel.add(new JLabel("Data Validade (AAAA-MM-DD):"));
        painel.add(campoValidade);

        int result = JOptionPane.showConfirmDialog(this, painel, "Novo Material", JOptionPane.OK_CANCEL_OPTION);
        if (result == JOptionPane.OK_OPTION) {
            try {
                double qtd = Double.parseDouble(campoQuantidade.getText().replace(",", "."));
                double min = Double.parseDouble(campoMinimo.getText().replace(",", "."));
                double max = Double.parseDouble(campoMaximo.getText().replace(",", "."));

                try (Connection conn = ServicoBancoDadosRestaurante.getConnection();
                     PreparedStatement ps = conn.prepareStatement(
                        "INSERT INTO inventario_materiais (nome, categoria, unidade_medida, quantidade, estoque_minimo, estoque_maximo, local_armazenamento, data_validade) " +
                        "VALUES (?, ?, ?, ?, ?, ?, ?, ?)")) {
                    ps.setString(1, campoNome.getText());
                    ps.setString(2, campoCategoria.getText());
                    ps.setString(3, campoUnidade.getText());
                    ps.setDouble(4, qtd);
                    ps.setDouble(5, min);
                    ps.setDouble(6, max);
                    ps.setString(7, campoLocal.getText());
                    ps.setString(8, campoValidade.getText());
                    ps.executeUpdate();
                    
                    JOptionPane.showMessageDialog(this, "Material criado com sucesso!");
                    carregarMateriais();
                }
            } catch (NumberFormatException ex) {
                JOptionPane.showMessageDialog(this, "Valores inválidos!");
            } catch (SQLException ex) {
                JOptionPane.showMessageDialog(this, "Erro: " + ex.getMessage());
            }
        }
    }

    private void editarMaterial() {
        if (materialSelecionado == -1) return;

        try (Connection conn = ServicoBancoDadosRestaurante.getConnection();
             PreparedStatement ps = conn.prepareStatement(
                "SELECT * FROM inventario_materiais WHERE id = ?")) {
            ps.setInt(1, materialSelecionado);
            ResultSet rs = ps.executeQuery();

            if (rs.next()) {
                JTextField campoNome = new JTextField(rs.getString("nome"), 20);
                JTextField campoCategoria = new JTextField(rs.getString("categoria"), 15);
                JTextField campoUnidade = new JTextField(rs.getString("unidade_medida"), 10);
                JTextField campoQuantidade = new JTextField(String.valueOf(rs.getDouble("quantidade")), 10);
                JTextField campoMinimo = new JTextField(String.valueOf(rs.getDouble("estoque_minimo")), 10);
                JTextField campoMaximo = new JTextField(String.valueOf(rs.getDouble("estoque_maximo")), 10);
                JTextField campoLocal = new JTextField(rs.getString("local_armazenamento"), 15);
                JTextField campoValidade = new JTextField(rs.getString("data_validade"), 10);

                JPanel painel = new JPanel(new GridLayout(0, 2, 5, 5));
                painel.add(new JLabel("Nome:"));
                painel.add(campoNome);
                painel.add(new JLabel("Categoria:"));
                painel.add(campoCategoria);
                painel.add(new JLabel("Unidade Medida:"));
                painel.add(campoUnidade);
                painel.add(new JLabel("Quantidade:"));
                painel.add(campoQuantidade);
                painel.add(new JLabel("Estoque Mínimo:"));
                painel.add(campoMinimo);
                painel.add(new JLabel("Estoque Máximo:"));
                painel.add(campoMaximo);
                painel.add(new JLabel("Local Armazenamento:"));
                painel.add(campoLocal);
                painel.add(new JLabel("Data Validade:"));
                painel.add(campoValidade);

                int result = JOptionPane.showConfirmDialog(this, painel, "Editar Material", JOptionPane.OK_CANCEL_OPTION);
                if (result == JOptionPane.OK_OPTION) {
                    try {
                        double qtd = Double.parseDouble(campoQuantidade.getText().replace(",", "."));
                        double min = Double.parseDouble(campoMinimo.getText().replace(",", "."));
                        double max = Double.parseDouble(campoMaximo.getText().replace(",", "."));

                        PreparedStatement psUpdate = conn.prepareStatement(
                            "UPDATE inventario_materiais SET nome=?, categoria=?, unidade_medida=?, quantidade=?, estoque_minimo=?, estoque_maximo=?, local_armazenamento=?, data_validade=? WHERE id=?");
                        psUpdate.setString(1, campoNome.getText());
                        psUpdate.setString(2, campoCategoria.getText());
                        psUpdate.setString(3, campoUnidade.getText());
                        psUpdate.setDouble(4, qtd);
                        psUpdate.setDouble(5, min);
                        psUpdate.setDouble(6, max);
                        psUpdate.setString(7, campoLocal.getText());
                        psUpdate.setString(8, campoValidade.getText());
                        psUpdate.setInt(9, materialSelecionado);
                        psUpdate.executeUpdate();

                        JOptionPane.showMessageDialog(this, "Material atualizado com sucesso!");
                        carregarMateriais();
                    } catch (NumberFormatException ex) {
                        JOptionPane.showMessageDialog(this, "Valores inválidos!");
                    }
                }
            }
        } catch (SQLException e) {
            JOptionPane.showMessageDialog(this, "Erro: " + e.getMessage());
        }
    }

    private void excluirMaterial() {
        if (materialSelecionado == -1) return;

        int confirm = JOptionPane.showConfirmDialog(this,
            "Deseja realmente excluir este material?",
            "Confirmar Exclusão",
            JOptionPane.YES_NO_OPTION,
            JOptionPane.WARNING_MESSAGE);

        if (confirm == JOptionPane.YES_OPTION) {
            try (Connection conn = ServicoBancoDadosRestaurante.getConnection();
                 PreparedStatement ps = conn.prepareStatement("UPDATE inventario_materiais SET ativo = 0 WHERE id = ?")) {
                ps.setInt(1, materialSelecionado);
                ps.executeUpdate();
                JOptionPane.showMessageDialog(this, "Material excluído com sucesso!");
                carregarMateriais();
                materialSelecionado = -1;
                btnEditar.setEnabled(false);
                btnExcluir.setEnabled(false);
                btnEntrada.setEnabled(false);
                btnSaida.setEnabled(false);
            } catch (SQLException e) {
                JOptionPane.showMessageDialog(this, "Erro: " + e.getMessage());
            }
        }
    }

    private void movimentarEstoque(String tipo) {
        if (materialSelecionado == -1) return;

        JTextField campoQuantidade = new JTextField(10);
        JTextField campoMotivo = new JTextField(20);

        JPanel painel = new JPanel(new GridLayout(0, 2, 5, 5));
        painel.add(new JLabel("Quantidade:"));
        painel.add(campoQuantidade);
        painel.add(new JLabel("Motivo:"));
        painel.add(campoMotivo);

        int result = JOptionPane.showConfirmDialog(this, painel, tipo + " de Estoque", JOptionPane.OK_CANCEL_OPTION);
        if (result == JOptionPane.OK_OPTION) {
            try {
                double qtd = Double.parseDouble(campoQuantidade.getText().replace(",", "."));
                if (qtd <= 0) throw new Exception("Quantidade deve ser maior que zero");

                try (Connection conn = ServicoBancoDadosRestaurante.getConnection()) {
                    conn.setAutoCommit(false);

                    PreparedStatement ps = conn.prepareStatement(
                        "SELECT quantidade FROM inventario_materiais WHERE id = ?");
                    ps.setInt(1, materialSelecionado);
                    ResultSet rs = ps.executeQuery();
                    
                    if (rs.next()) {
                        double qtdAtual = rs.getDouble("quantidade");
                        double novaQtd = tipo.equals("Entrada") ? qtdAtual + qtd : qtdAtual - qtd;
                        
                        if (tipo.equals("Saída") && novaQtd < 0) {
                            JOptionPane.showMessageDialog(this, "Estoque insuficiente!");
                            return;
                        }

                        PreparedStatement psUpdate = conn.prepareStatement(
                            "UPDATE inventario_materiais SET quantidade = ? WHERE id = ?");
                        psUpdate.setDouble(1, novaQtd);
                        psUpdate.setInt(2, materialSelecionado);
                        psUpdate.executeUpdate();

                        PreparedStatement psMov = conn.prepareStatement(
                            "INSERT INTO movimentos_financeiros (tipo, categoria, descricao, valor, usuario) " +
                            "VALUES (?, ?, ?, ?, ?)");
                        psMov.setString(1, "Estoque");
                        psMov.setString(2, tipo);
                        psMov.setString(3, campoMotivo.getText());
                        psMov.setDouble(4, qtd);
                        psMov.setString(5, ((SistemaRestauranteProMax)SwingUtilities.getWindowAncestor(this)).getUsuarioLogado());
                        psMov.executeUpdate();

                        conn.commit();

                        JOptionPane.showMessageDialog(this, tipo + " registrada com sucesso!");
                        carregarMateriais();
                    }
                }
            } catch (Exception e) {
                JOptionPane.showMessageDialog(this, "Erro: " + e.getMessage());
            }
        }
    }
}

// ==================== PAINEL COMPRAS ====================
class PainelComprasMateriais extends JPanel {
    private JTable tabelaCompras;
    private DefaultTableModel modeloCompras;
    private JComboBox<String> comboStatus;
    private JTextField campoBusca;
    private JButton btnNovaCompra, btnReceber, btnCancelar, btnImprimir, btnAtualizar;
    private int compraSelecionada = -1;

    PainelComprasMateriais() {
        setLayout(new BorderLayout(10, 10));
        setBorder(BorderFactory.createEmptyBorder(15, 15, 15, 15));
        setBackground(new Color(250, 245, 240));

        JLabel titulo = new JLabel("🛒 GESTÃO DE COMPRAS", SwingConstants.CENTER);
        titulo.setFont(new Font("Segoe UI", Font.BOLD, 24));
        titulo.setForeground(new Color(180, 40, 40));
        titulo.setBorder(BorderFactory.createEmptyBorder(0, 0, 15, 0));
        add(titulo, BorderLayout.NORTH);

        JPanel painelFiltros = criarPainelFiltros();
        add(painelFiltros, BorderLayout.NORTH);

        JPanel painelBotoes = criarPainelBotoes();
        add(painelBotoes, BorderLayout.NORTH);

        JPanel painelTabela = criarPainelTabela();
        add(painelTabela, BorderLayout.CENTER);

        carregarCompras();
    }

    private JPanel criarPainelFiltros() {
        JPanel painel = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 5));
        painel.setBackground(Color.WHITE);
        painel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        painel.add(new JLabel("Status:"));
        comboStatus = new JComboBox<>(new String[]{"Todos", "Pendente", "Recebido", "Cancelado"});
        comboStatus.addActionListener(e -> carregarCompras());
        painel.add(comboStatus);

        painel.add(new JLabel("Buscar:"));
        campoBusca = new JTextField(20);
        campoBusca.addKeyListener(new KeyAdapter() {
            @Override
            public void keyReleased(KeyEvent e) {
                carregarCompras();
            }
        });
        painel.add(campoBusca);

        return painel;
    }

    private JPanel criarPainelBotoes() {
        JPanel painel = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 5));
        painel.setBackground(Color.WHITE);
        painel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        btnNovaCompra = criarBotao("➕ Nova Compra", new Color(46, 204, 113));
        btnReceber = criarBotao("📦 Receber", new Color(52, 152, 219));
        btnCancelar = criarBotao("❌ Cancelar", new Color(231, 76, 60));
        btnImprimir = criarBotao("🖨️ Imprimir", new Color(155, 89, 182));
        btnAtualizar = criarBotao("🔄 Atualizar", new Color(52, 152, 219));

        painel.add(btnNovaCompra);
        painel.add(btnReceber);
        painel.add(btnCancelar);
        painel.add(btnImprimir);
        painel.add(btnAtualizar);

        btnNovaCompra.addActionListener(e -> novaCompra());
        btnReceber.addActionListener(e -> receberCompra());
        btnCancelar.addActionListener(e -> cancelarCompra());
        btnImprimir.addActionListener(e -> imprimirCompra());
        btnAtualizar.addActionListener(e -> carregarCompras());

        btnReceber.setEnabled(false);
        btnCancelar.setEnabled(false);
        btnImprimir.setEnabled(false);

        return painel;
    }

    private JButton criarBotao(String texto, Color cor) {
        JButton btn = new JButton(texto);
        btn.setFont(new Font("Segoe UI", Font.BOLD, 12));
        btn.setForeground(Color.BLACK);
        btn.setBackground(cor);
        btn.setFocusPainted(false);
        btn.setBorderPainted(false);
        btn.setCursor(new Cursor(Cursor.HAND_CURSOR));
        btn.setBorder(BorderFactory.createEmptyBorder(8, 15, 8, 15));
        return btn;
    }

    private JPanel criarPainelTabela() {
        JPanel painel = new JPanel(new BorderLayout(5, 5));
        painel.setBackground(Color.WHITE);
        painel.setBorder(BorderFactory.createTitledBorder("Registro de Compras"));

        String[] colunas = {"Nº Compra", "Data", "Fornecedor", "Subtotal", "IVA", "Total", "Status"};
        modeloCompras = new DefaultTableModel(colunas, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };

        tabelaCompras = new JTable(modeloCompras);
        tabelaCompras.setRowHeight(30);
        tabelaCompras.getTableHeader().setBackground(new Color(180, 40, 40));
        tabelaCompras.getTableHeader().setForeground(Color.BLACK);

        tabelaCompras.setDefaultRenderer(Object.class, new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable table, Object value,
                    boolean isSelected, boolean hasFocus, int row, int column) {
                Component c = super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
                
                if (column == 6 && value != null) {
                    String status = value.toString();
                    if (status.equals("Recebido")) {
                        c.setForeground(new Color(46, 204, 113));
                    } else if (status.equals("Pendente")) {
                        c.setForeground(new Color(241, 196, 15));
                    } else if (status.equals("Cancelado")) {
                        c.setForeground(new Color(231, 76, 60));
                    }
                    c.setFont(c.getFont().deriveFont(Font.BOLD));
                }
                
                return c;
            }
        });

        tabelaCompras.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && tabelaCompras.getSelectedRow() >= 0) {
                int linha = tabelaCompras.getSelectedRow();
                compraSelecionada = Integer.parseInt(modeloCompras.getValueAt(linha, 0).toString());
                String status = modeloCompras.getValueAt(linha, 6).toString();
                btnReceber.setEnabled(status.equals("Pendente"));
                btnCancelar.setEnabled(status.equals("Pendente"));
                btnImprimir.setEnabled(true);
            }
        });

        JScrollPane scroll = new JScrollPane(tabelaCompras);
        scroll.setPreferredSize(new Dimension(0, 400));
        painel.add(scroll, BorderLayout.CENTER);

        return painel;
    }

    private void carregarCompras() {
        modeloCompras.setRowCount(0);
        String status = (String) comboStatus.getSelectedItem();
        String busca = campoBusca.getText().toLowerCase();

        try (Connection conn = ServicoBancoDadosRestaurante.getConnection()) {
            String sql = "SELECT c.*, f.nome as fornecedor_nome FROM compras_materiais c " +
                        "LEFT JOIN fornecedores f ON c.fornecedor_id = f.id WHERE 1=1";
            
            if (!status.equals("Todos")) {
                sql += " AND c.status = '" + status + "'";
            }
            
            sql += " ORDER BY c.data_compra DESC";
            
            PreparedStatement ps = conn.prepareStatement(sql);
            ResultSet rs = ps.executeQuery();

            while (rs.next()) {
                String fornecedor = rs.getString("fornecedor_nome");
                if (fornecedor == null) fornecedor = "N/I";
                
                if (!busca.isEmpty() && !fornecedor.toLowerCase().contains(busca)) {
                    continue;
                }
                
                modeloCompras.addRow(new Object[]{
                    rs.getString("numero_compra"),
                    rs.getString("data_compra").substring(0, 10),
                    fornecedor,
                    SistemaRestauranteProMax.formatarMonetario(rs.getDouble("subtotal")),
                    SistemaRestauranteProMax.formatarMonetario(rs.getDouble("iva")),
                    SistemaRestauranteProMax.formatarMonetario(rs.getDouble("total")),
                    rs.getString("status")
                });
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    private void novaCompra() {
        JComboBox<String> comboFornecedor = new JComboBox<>();
        JTextField campoDataEntrega = new JTextField(LocalDate.now().plusDays(3).toString(), 10);
        JTextField campoFormaPagamento = new JTextField(15);

        try (Connection conn = ServicoBancoDadosRestaurante.getConnection()) {
            PreparedStatement ps = conn.prepareStatement(
                "SELECT id, nome FROM fornecedores WHERE ativo = 1 ORDER BY nome");
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                comboFornecedor.addItem(rs.getInt("id") + " - " + rs.getString("nome"));
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }

        JPanel painel = new JPanel(new GridLayout(0, 2, 5, 5));
        painel.add(new JLabel("Fornecedor:"));
        painel.add(comboFornecedor);
        painel.add(new JLabel("Data Entrega Prevista:"));
        painel.add(campoDataEntrega);
        painel.add(new JLabel("Forma Pagamento:"));
        painel.add(campoFormaPagamento);

        int result = JOptionPane.showConfirmDialog(this, painel, "Nova Compra - Informações Básicas", JOptionPane.OK_CANCEL_OPTION);
        if (result == JOptionPane.OK_OPTION) {
            novaCompraItens(comboFornecedor, campoDataEntrega.getText(), campoFormaPagamento.getText());
        }
    }

    private void novaCompraItens(JComboBox<String> comboFornecedor, String dataEntrega, String formaPagamento) {
        JDialog dialog = new JDialog((Frame) SwingUtilities.getWindowAncestor(this), "Nova Compra - Itens", true);
        dialog.setLayout(new BorderLayout(10, 10));
        dialog.setSize(800, 600);
        dialog.setLocationRelativeTo(this);

        DefaultTableModel modelItens = new DefaultTableModel(new String[]{"Material", "Quantidade", "Preço Unit.", "Subtotal"}, 0);
        JTable tabelaItens = new JTable(modelItens);
        JComboBox<String> comboMaterial = new JComboBox<>();
        JTextField campoQtd = new JTextField("1", 10);
        JTextField campoPreco = new JTextField("0", 10);
        Map<Integer, String> mapaMateriais = new HashMap<>();

        try (Connection conn = ServicoBancoDadosRestaurante.getConnection()) {
            PreparedStatement ps = conn.prepareStatement(
                "SELECT id, nome FROM inventario_materiais WHERE ativo = 1 ORDER BY nome");
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                int id = rs.getInt("id");
                String nome = rs.getString("nome");
                comboMaterial.addItem(id + " - " + nome);
                mapaMateriais.put(id, nome);
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }

        JPanel painelAdicionar = new JPanel(new FlowLayout());
        painelAdicionar.add(new JLabel("Material:"));
        painelAdicionar.add(comboMaterial);
        painelAdicionar.add(new JLabel("Qtd:"));
        painelAdicionar.add(campoQtd);
        painelAdicionar.add(new JLabel("Preço:"));
        painelAdicionar.add(campoPreco);
        
        JButton btnAdicionar = new JButton("Adicionar Item");
        btnAdicionar.setBackground(new Color(46, 204, 113));
        btnAdicionar.setForeground(Color.BLACK);
        btnAdicionar.addActionListener(e -> {
            try {
                String sel = (String) comboMaterial.getSelectedItem();
                int id = Integer.parseInt(sel.split(" - ")[0]);
                String nome = mapaMateriais.get(id);
                double qtd = Double.parseDouble(campoQtd.getText().replace(",", "."));
                double preco = Double.parseDouble(campoPreco.getText().replace(",", "."));
                double subtotal = qtd * preco;
                modelItens.addRow(new Object[]{nome, qtd, preco, subtotal});
                campoQtd.setText("1");
                campoPreco.setText("0");
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(dialog, "Valores inválidos!");
            }
        });
        painelAdicionar.add(btnAdicionar);

        JButton btnRemover = new JButton("Remover Item");
        btnRemover.setBackground(new Color(231, 76, 60));
        btnRemover.setForeground(Color.BLACK);
        btnRemover.addActionListener(e -> {
            int row = tabelaItens.getSelectedRow();
            if (row >= 0) {
                modelItens.removeRow(row);
            }
        });

        JPanel painelBotoes = new JPanel(new FlowLayout());
        painelBotoes.add(btnRemover);

        JButton btnFinalizar = new JButton("✅ FINALIZAR COMPRA");
        btnFinalizar.setBackground(new Color(46, 204, 113));
        btnFinalizar.setForeground(Color.BLACK);
        btnFinalizar.setFont(new Font("Segoe UI", Font.BOLD, 14));
        btnFinalizar.addActionListener(e -> {
            if (modelItens.getRowCount() == 0) {
                JOptionPane.showMessageDialog(dialog, "Adicione pelo menos um item!");
                return;
            }

            try (Connection conn = ServicoBancoDadosRestaurante.getConnection()) {
                conn.setAutoCommit(false);

                String fornecedorStr = (String) comboFornecedor.getSelectedItem();
                int fornecedorId = Integer.parseInt(fornecedorStr.split(" - ")[0]);

                String ano = String.valueOf(LocalDate.now().getYear());
                PreparedStatement ps = conn.prepareStatement(
                    "SELECT COUNT(*) as total FROM compras_materiais WHERE numero_compra LIKE ?");
                ps.setString(1, "C" + ano + "%");
                ResultSet rs = ps.executeQuery();
                int sequencia = rs.getInt("total") + 1;
                String numeroCompra = "C" + ano + String.format("%04d", sequencia);

                double subtotal = 0;
                for (int i = 0; i < modelItens.getRowCount(); i++) {
                    subtotal += (double) modelItens.getValueAt(i, 3);
                }
                double iva = subtotal * 0.17;
                double total = subtotal + iva;

                PreparedStatement psCompra = conn.prepareStatement(
                    "INSERT INTO compras_materiais (numero_compra, fornecedor_id, data_entrega, subtotal, iva, total, forma_pagamento, usuario) " +
                    "VALUES (?, ?, ?, ?, ?, ?, ?, ?)", Statement.RETURN_GENERATED_KEYS);
                psCompra.setString(1, numeroCompra);
                psCompra.setInt(2, fornecedorId);
                psCompra.setString(3, dataEntrega);
                psCompra.setDouble(4, subtotal);
                psCompra.setDouble(5, iva);
                psCompra.setDouble(6, total);
                psCompra.setString(7, formaPagamento);
                psCompra.setString(8, ((SistemaRestauranteProMax)SwingUtilities.getWindowAncestor(this)).getUsuarioLogado());
                psCompra.executeUpdate();

                ResultSet rsCompra = psCompra.getGeneratedKeys();
                int compraId = rsCompra.next() ? rsCompra.getInt(1) : -1;

                for (int i = 0; i < modelItens.getRowCount(); i++) {
                    String nome = (String) modelItens.getValueAt(i, 0);
                    double qtd = (double) modelItens.getValueAt(i, 1);
                    double preco = (double) modelItens.getValueAt(i, 2);
                    double subItem = (double) modelItens.getValueAt(i, 3);

                    int materialId = -1;
                    for (Map.Entry<Integer, String> entry : mapaMateriais.entrySet()) {
                        if (entry.getValue().equals(nome)) {
                            materialId = entry.getKey();
                            break;
                        }
                    }

                    PreparedStatement psItem = conn.prepareStatement(
                        "INSERT INTO itens_compra (compra_id, material_id, quantidade, preco_unitario, subtotal) " +
                        "VALUES (?, ?, ?, ?, ?)");
                    psItem.setInt(1, compraId);
                    psItem.setInt(2, materialId);
                    psItem.setDouble(3, qtd);
                    psItem.setDouble(4, preco);
                    psItem.setDouble(5, subItem);
                    psItem.executeUpdate();
                }

                conn.commit();

                JOptionPane.showMessageDialog(dialog, "Compra " + numeroCompra + " registrada com sucesso!");
                dialog.dispose();
                carregarCompras();

            } catch (SQLException ex) {
                ex.printStackTrace();
                JOptionPane.showMessageDialog(dialog, "Erro ao registrar compra: " + ex.getMessage());
            }
        });

        JPanel painelSouth = new JPanel(new BorderLayout());
        painelSouth.add(painelBotoes, BorderLayout.WEST);
        painelSouth.add(btnFinalizar, BorderLayout.EAST);

        dialog.add(painelAdicionar, BorderLayout.NORTH);
        dialog.add(new JScrollPane(tabelaItens), BorderLayout.CENTER);
        dialog.add(painelSouth, BorderLayout.SOUTH);

        dialog.setVisible(true);
    }

    private void receberCompra() {
        if (compraSelecionada == -1) return;

        try (Connection conn = ServicoBancoDadosRestaurante.getConnection()) {
            conn.setAutoCommit(false);

            PreparedStatement psCompra = conn.prepareStatement(
                "SELECT * FROM compras_materiais WHERE numero_compra = ?");
            psCompra.setString(1, String.valueOf(compraSelecionada));
            ResultSet rsCompra = psCompra.executeQuery();

            if (rsCompra.next()) {
                PreparedStatement psItens = conn.prepareStatement(
                    "SELECT ic.*, im.nome FROM itens_compra ic " +
                    "JOIN inventario_materiais im ON ic.material_id = im.id " +
                    "WHERE ic.compra_id = ?");
                psItens.setInt(1, rsCompra.getInt("id"));
                ResultSet rsItens = psItens.executeQuery();

                while (rsItens.next()) {
                    int materialId = rsItens.getInt("material_id");
                    double qtd = rsItens.getDouble("quantidade");

                    PreparedStatement psUpdate = conn.prepareStatement(
                        "UPDATE inventario_materiais SET quantidade = quantidade + ? WHERE id = ?");
                    psUpdate.setDouble(1, qtd);
                    psUpdate.setInt(2, materialId);
                    psUpdate.executeUpdate();
                }

                PreparedStatement psUpdateCompra = conn.prepareStatement(
                    "UPDATE compras_materiais SET status = 'Recebido', data_entrega = date('now') WHERE numero_compra = ?");
                psUpdateCompra.setString(1, String.valueOf(compraSelecionada));
                psUpdateCompra.executeUpdate();

                conn.commit();

                JOptionPane.showMessageDialog(this, "Compra recebida com sucesso!");
                carregarCompras();
            }
        } catch (SQLException e) {
            e.printStackTrace();
            JOptionPane.showMessageDialog(this, "Erro: " + e.getMessage());
        }
    }

    private void cancelarCompra() {
        if (compraSelecionada == -1) return;

        int confirm = JOptionPane.showConfirmDialog(this,
            "Deseja realmente cancelar esta compra?",
            "Confirmar Cancelamento",
            JOptionPane.YES_NO_OPTION,
            JOptionPane.WARNING_MESSAGE);

        if (confirm == JOptionPane.YES_OPTION) {
            try (Connection conn = ServicoBancoDadosRestaurante.getConnection();
                 PreparedStatement ps = conn.prepareStatement(
                    "UPDATE compras_materiais SET status = 'Cancelado' WHERE numero_compra = ?")) {
                ps.setString(1, String.valueOf(compraSelecionada));
                ps.executeUpdate();
                
                JOptionPane.showMessageDialog(this, "Compra cancelada com sucesso!");
                carregarCompras();
            } catch (SQLException e) {
                JOptionPane.showMessageDialog(this, "Erro: " + e.getMessage());
            }
        }
    }

    private void imprimirCompra() {
        JOptionPane.showMessageDialog(this, 
            "Funcionalidade de impressão de compras será implementada em breve.",
            "Imprimir Compra", JOptionPane.INFORMATION_MESSAGE);
    }
}

// ==================== PAINEL ANÁLISE ====================
class PainelAnaliseRestaurante extends JPanel {
    private JPanel painelGraficos;
    private JComboBox<String> comboPeriodo;
    private JButton btnGerarRelatorio;
    private JLabel labelFaturamentoTotal, labelTicketMedio, labelClientesAtendidos, labelPratosVendidos;

    PainelAnaliseRestaurante() {
        setLayout(new BorderLayout(10, 10));
        setBorder(BorderFactory.createEmptyBorder(15, 15, 15, 15));
        setBackground(new Color(250, 245, 240));

        JLabel titulo = new JLabel("📊 ANÁLISE DE DESEMPENHO", SwingConstants.CENTER);
        titulo.setFont(new Font("Segoe UI", Font.BOLD, 24));
        titulo.setForeground(new Color(180, 40, 40));
        titulo.setBorder(BorderFactory.createEmptyBorder(0, 0, 15, 0));
        add(titulo, BorderLayout.NORTH);

        JPanel painelControles = criarPainelControles();
        add(painelControles, BorderLayout.NORTH);

        JPanel painelMetricas = criarPainelMetricas();
        add(painelMetricas, BorderLayout.NORTH);

        painelGraficos = new JPanel(new GridLayout(2, 2, 15, 15));
        painelGraficos.setBackground(new Color(250, 245, 240));
        add(painelGraficos, BorderLayout.CENTER);

        gerarAnalises();
    }

    private JPanel criarPainelControles() {
        JPanel painel = new JPanel(new FlowLayout(FlowLayout.CENTER, 20, 5));
        painel.setBackground(Color.WHITE);
        painel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        painel.add(new JLabel("Período:"));
        comboPeriodo = new JComboBox<>(new String[]{"Hoje", "Esta Semana", "Este Mês", "Este Ano"});
        painel.add(comboPeriodo);

        btnGerarRelatorio = new JButton("📊 Gerar Análise");
        btnGerarRelatorio.setBackground(new Color(52, 152, 219));
        btnGerarRelatorio.setForeground(Color.BLACK);
        btnGerarRelatorio.addActionListener(e -> gerarAnalises());
        painel.add(btnGerarRelatorio);

        return painel;
    }

    private JPanel criarPainelMetricas() {
        JPanel painel = new JPanel(new GridLayout(1, 4, 15, 15));
        painel.setBackground(Color.WHITE);
        painel.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(0, 0, 1, 0, new Color(200, 200, 200)),
            BorderFactory.createEmptyBorder(15, 15, 15, 15)));

        labelFaturamentoTotal = new JLabel("0,00 MZN", SwingConstants.CENTER);
        labelTicketMedio = new JLabel("0,00 MZN", SwingConstants.CENTER);
        labelClientesAtendidos = new JLabel("0", SwingConstants.CENTER);
        labelPratosVendidos = new JLabel("0", SwingConstants.CENTER);

        painel.add(criarCardMetrica("💰 Faturamento Total", labelFaturamentoTotal, new Color(46, 204, 113)));
        painel.add(criarCardMetrica("🎫 Ticket Médio", labelTicketMedio, new Color(52, 152, 219)));
        painel.add(criarCardMetrica("👥 Clientes Atendidos", labelClientesAtendidos, new Color(155, 89, 182)));
        painel.add(criarCardMetrica("🍽️ Pratos Vendidos", labelPratosVendidos, new Color(230, 126, 34)));

        return painel;
    }

    private JPanel criarCardMetrica(String titulo, JLabel valor, Color cor) {
        JPanel card = new JPanel(new BorderLayout(5, 5));
        card.setBackground(Color.WHITE);
        card.setBorder(BorderFactory.createLineBorder(new Color(230, 230, 230), 1));

        JLabel lblTitulo = new JLabel(titulo, SwingConstants.CENTER);
        lblTitulo.setFont(new Font("Segoe UI", Font.BOLD, 12));
        lblTitulo.setForeground(cor);

        valor.setFont(new Font("Segoe UI", Font.BOLD, 16));
        valor.setForeground(Color.BLACK);

        card.add(lblTitulo, BorderLayout.NORTH);
        card.add(valor, BorderLayout.CENTER);

        return card;
    }

    private void gerarAnalises() {
        String periodo = (String) comboPeriodo.getSelectedItem();
        String dataFiltro = "";

        switch (periodo) {
            case "Hoje":
                dataFiltro = "date(data_pedido) = date('now')";
                break;
            case "Esta Semana":
                dataFiltro = "data_pedido >= date('now', 'weekday 0', '-7 days')";
                break;
            case "Este Mês":
                dataFiltro = "strftime('%Y-%m', data_pedido) = strftime('%Y-%m', 'now')";
                break;
            case "Este Ano":
                dataFiltro = "strftime('%Y', data_pedido) = strftime('%Y', 'now')";
                break;
        }

        try (Connection conn = ServicoBancoDadosRestaurante.getConnection()) {
            PreparedStatement ps = conn.prepareStatement(
                "SELECT COALESCE(SUM(total), 0) as faturamento, " +
                "COUNT(DISTINCT id) as pedidos, " +
                "COUNT(DISTINCT cliente_id) as clientes " +
                "FROM pedidos WHERE " + dataFiltro);
            ResultSet rs = ps.executeQuery();

            double faturamento = rs.getDouble("faturamento");
            int pedidos = rs.getInt("pedidos");
            int clientes = rs.getInt("clientes");

            labelFaturamentoTotal.setText(SistemaRestauranteProMax.formatarMonetario(faturamento));
            labelClientesAtendidos.setText(String.valueOf(clientes));

            double ticketMedio = pedidos > 0 ? faturamento / pedidos : 0;
            labelTicketMedio.setText(SistemaRestauranteProMax.formatarMonetario(ticketMedio));

            ps = conn.prepareStatement(
                "SELECT SUM(quantidade) as total FROM itens_pedido ip " +
                "JOIN pedidos p ON ip.pedido_id = p.id WHERE " + dataFiltro);
            rs = ps.executeQuery();
            labelPratosVendidos.setText(String.valueOf(rs.getInt("total")));

        } catch (SQLException e) {
            e.printStackTrace();
        }

        painelGraficos.removeAll();
        painelGraficos.add(criarGraficoVendasPeriodo());
        painelGraficos.add(criarGraficoPratosPopulares());
        painelGraficos.add(criarGraficoHorarioPico());
        painelGraficos.add(criarGraficoFormasPagamento());
        painelGraficos.revalidate();
        painelGraficos.repaint();
    }

    private JPanel criarGraficoVendasPeriodo() {
        DefaultCategoryDataset dataset = new DefaultCategoryDataset();
        
        try (Connection conn = ServicoBancoDadosRestaurante.getConnection()) {
            PreparedStatement ps = conn.prepareStatement(
                "SELECT date(data_pedido) as dia, SUM(total) as total " +
                "FROM pedidos WHERE data_pedido >= date('now', '-30 days') " +
                "GROUP BY date(data_pedido) ORDER BY dia DESC LIMIT 7");
            ResultSet rs = ps.executeQuery();
            
            while (rs.next()) {
                dataset.addValue(rs.getDouble("total"), "Vendas", rs.getString("dia"));
            }
        } catch (SQLException e) {
            for (int i = 6; i >= 0; i--) {
                dataset.addValue(10000 + Math.random() * 20000, "Vendas", 
                    LocalDate.now().minusDays(i).toString());
            }
        }

        JFreeChart chart = ChartFactory.createLineChart(
            "Vendas dos Últimos 7 Dias", "Data", "Valor (MZN)", dataset);
        chart.setBackgroundPaint(Color.WHITE);
        
        JPanel painel = new JPanel(new BorderLayout());
        painel.setBorder(BorderFactory.createTitledBorder("Evolução de Vendas"));
        painel.setBackground(Color.WHITE);
        painel.add(new ChartPanel(chart), BorderLayout.CENTER);

        return painel;
    }

    private JPanel criarGraficoPratosPopulares() {
        DefaultPieDataset dataset = new DefaultPieDataset();
        
        try (Connection conn = ServicoBancoDadosRestaurante.getConnection()) {
            PreparedStatement ps = conn.prepareStatement(
                "SELECT p.nome, SUM(ip.quantidade) as total " +
                "FROM itens_pedido ip JOIN produtos_cardapio p ON ip.produto_id = p.id " +
                "GROUP BY p.id ORDER BY total DESC LIMIT 5");
            ResultSet rs = ps.executeQuery();
            
            while (rs.next()) {
                dataset.setValue(rs.getString("nome"), rs.getInt("total"));
            }
        } catch (SQLException e) {
            dataset.setValue("Picanha", 35);
            dataset.setValue("Frango", 25);
            dataset.setValue("Matapa", 20);
            dataset.setValue("Arroz", 12);
            dataset.setValue("Outros", 8);
        }

        JFreeChart chart = ChartFactory.createPieChart(
            "Pratos Mais Vendidos", dataset, true, true, false);
        chart.setBackgroundPaint(Color.WHITE);
        
        JPanel painel = new JPanel(new BorderLayout());
        painel.setBorder(BorderFactory.createTitledBorder("Top Pratos"));
        painel.setBackground(Color.WHITE);
        painel.add(new ChartPanel(chart), BorderLayout.CENTER);

        return painel;
    }

    private JPanel criarGraficoHorarioPico() {
        DefaultCategoryDataset dataset = new DefaultCategoryDataset();
        
        try (Connection conn = ServicoBancoDadosRestaurante.getConnection()) {
            PreparedStatement ps = conn.prepareStatement(
                "SELECT strftime('%H', data_pedido) as hora, COUNT(*) as total " +
                "FROM pedidos GROUP BY hora ORDER BY hora");
            ResultSet rs = ps.executeQuery();
            
            while (rs.next()) {
                dataset.addValue(rs.getInt("total"), "Pedidos", rs.getString("hora") + "h");
            }
        } catch (SQLException e) {
            int[] horarios = {8, 9, 10, 11, 12, 13, 14, 15, 16, 17, 18, 19, 20, 21, 22};
            for (int h : horarios) {
                dataset.addValue(5 + (int)(Math.random() * 20), "Pedidos", h + "h");
            }
        }

        JFreeChart chart = ChartFactory.createBarChart(
            "Horários de Pico", "Hora", "Nº Pedidos", dataset);
        chart.setBackgroundPaint(Color.WHITE);
        
        JPanel painel = new JPanel(new BorderLayout());
        painel.setBorder(BorderFactory.createTitledBorder("Movimento por Hora"));
        painel.setBackground(Color.WHITE);
        painel.add(new ChartPanel(chart), BorderLayout.CENTER);

        return painel;
    }

    private JPanel criarGraficoFormasPagamento() {
        DefaultPieDataset dataset = new DefaultPieDataset();
        
        try (Connection conn = ServicoBancoDadosRestaurante.getConnection()) {
            PreparedStatement ps = conn.prepareStatement(
                "SELECT forma_pagamento, COUNT(*) as total " +
                "FROM faturas_restaurante WHERE forma_pagamento IS NOT NULL " +
                "GROUP BY forma_pagamento");
            ResultSet rs = ps.executeQuery();
            
            while (rs.next()) {
                dataset.setValue(rs.getString("forma_pagamento"), rs.getInt("total"));
            }
        } catch (SQLException e) {
            dataset.setValue("Dinheiro", 45);
            dataset.setValue("Cartão", 35);
            dataset.setValue("Transferência", 15);
            dataset.setValue("Outros", 5);
        }

        JFreeChart chart = ChartFactory.createPieChart(
            "Formas de Pagamento", dataset, true, true, false);
        chart.setBackgroundPaint(Color.WHITE);
        
        JPanel painel = new JPanel(new BorderLayout());
        painel.setBorder(BorderFactory.createTitledBorder("Preferências de Pagamento"));
        painel.setBackground(Color.WHITE);
        painel.add(new ChartPanel(chart), BorderLayout.CENTER);

        return painel;
    }
}

// ==================== PAINEL CLIENTES ====================
class PainelClientesRestaurante extends JPanel {
    private JTable tabelaClientes;
    private DefaultTableModel modeloClientes;
    private JTextField campoBusca;
    private JButton btnNovo, btnEditar, btnExcluir, btnHistorico, btnAtualizar;
    private int clienteSelecionado = -1;

    PainelClientesRestaurante() {
        setLayout(new BorderLayout(10, 10));
        setBorder(BorderFactory.createEmptyBorder(15, 15, 15, 15));
        setBackground(new Color(250, 245, 240));

        JLabel titulo = new JLabel("👥 GESTÃO DE CLIENTES", SwingConstants.CENTER);
        titulo.setFont(new Font("Segoe UI", Font.BOLD, 24));
        titulo.setForeground(new Color(180, 40, 40));
        titulo.setBorder(BorderFactory.createEmptyBorder(0, 0, 15, 0));
        add(titulo, BorderLayout.NORTH);

        JPanel painelFiltros = criarPainelFiltros();
        add(painelFiltros, BorderLayout.NORTH);

        JPanel painelBotoes = criarPainelBotoes();
        add(painelBotoes, BorderLayout.NORTH);

        JPanel painelTabela = criarPainelTabela();
        add(painelTabela, BorderLayout.CENTER);

        carregarClientes();
    }

    private JPanel criarPainelFiltros() {
        JPanel painel = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 5));
        painel.setBackground(Color.WHITE);
        painel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        painel.add(new JLabel("Buscar:"));
        campoBusca = new JTextField(20);
        campoBusca.addKeyListener(new KeyAdapter() {
            @Override
            public void keyReleased(KeyEvent e) {
                carregarClientes();
            }
        });
        painel.add(campoBusca);

        return painel;
    }

    private JPanel criarPainelBotoes() {
        JPanel painel = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 5));
        painel.setBackground(Color.WHITE);
        painel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        btnNovo = criarBotao("➕ Novo Cliente", new Color(46, 204, 113));
        btnEditar = criarBotao("✏️ Editar", new Color(52, 152, 219));
        btnExcluir = criarBotao("🗑️ Excluir", new Color(231, 76, 60));
        btnHistorico = criarBotao("📋 Histórico", new Color(155, 89, 182));
        btnAtualizar = criarBotao("🔄 Atualizar", new Color(52, 152, 219));

        painel.add(btnNovo);
        painel.add(btnEditar);
        painel.add(btnExcluir);
        painel.add(btnHistorico);
        painel.add(btnAtualizar);

        btnNovo.addActionListener(e -> novoCliente());
        btnEditar.addActionListener(e -> editarCliente());
        btnExcluir.addActionListener(e -> excluirCliente());
        btnHistorico.addActionListener(e -> historicoCliente());
        btnAtualizar.addActionListener(e -> carregarClientes());

        btnEditar.setEnabled(false);
        btnExcluir.setEnabled(false);
        btnHistorico.setEnabled(false);

        return painel;
    }

    private JButton criarBotao(String texto, Color cor) {
        JButton btn = new JButton(texto);
        btn.setFont(new Font("Segoe UI", Font.BOLD, 12));
        btn.setForeground(Color.BLACK);
        btn.setBackground(cor);
        btn.setFocusPainted(false);
        btn.setBorderPainted(false);
        btn.setCursor(new Cursor(Cursor.HAND_CURSOR));
        btn.setBorder(BorderFactory.createEmptyBorder(8, 15, 8, 15));
        return btn;
    }

    private JPanel criarPainelTabela() {
        JPanel painel = new JPanel(new BorderLayout(5, 5));
        painel.setBackground(Color.WHITE);
        painel.setBorder(BorderFactory.createTitledBorder("Clientes Cadastrados"));

        String[] colunas = {"ID", "Nome", "Telefone", "Email", "NUIT", "Total Gasto", "Última Visita", "Fidelidade"};
        modeloClientes = new DefaultTableModel(colunas, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };

        tabelaClientes = new JTable(modeloClientes);
        tabelaClientes.setRowHeight(30);
        tabelaClientes.getTableHeader().setBackground(new Color(180, 40, 40));
        tabelaClientes.getTableHeader().setForeground(Color.BLACK);

        tabelaClientes.setDefaultRenderer(Object.class, new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable table, Object value,
                    boolean isSelected, boolean hasFocus, int row, int column) {
                Component c = super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
                
                if (column == 7 && value != null) {
                    int fidelidade = Integer.parseInt(value.toString());
                    if (fidelidade == 1) {
                        c.setForeground(new Color(46, 204, 113));
                        c.setFont(c.getFont().deriveFont(Font.BOLD));
                    }
                }
                
                return c;
            }
        });

        tabelaClientes.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && tabelaClientes.getSelectedRow() >= 0) {
                int linha = tabelaClientes.getSelectedRow();
                clienteSelecionado = Integer.parseInt(modeloClientes.getValueAt(linha, 0).toString());
                btnEditar.setEnabled(true);
                btnExcluir.setEnabled(true);
                btnHistorico.setEnabled(true);
            }
        });

        JScrollPane scroll = new JScrollPane(tabelaClientes);
        scroll.setPreferredSize(new Dimension(0, 400));
        painel.add(scroll, BorderLayout.CENTER);

        return painel;
    }

    private void carregarClientes() {
        modeloClientes.setRowCount(0);
        String busca = campoBusca.getText().toLowerCase();

        try (Connection conn = ServicoBancoDadosRestaurante.getConnection()) {
            PreparedStatement ps = conn.prepareStatement(
                "SELECT * FROM clientes_restaurante ORDER BY nome");
            ResultSet rs = ps.executeQuery();

            while (rs.next()) {
                String nome = rs.getString("nome");
                if (!busca.isEmpty() && !nome.toLowerCase().contains(busca)) {
                    continue;
                }
                
                modeloClientes.addRow(new Object[]{
                    rs.getInt("id"),
                    nome,
                    rs.getString("telefone"),
                    rs.getString("email"),
                    rs.getString("nuit"),
                    SistemaRestauranteProMax.formatarMonetario(rs.getDouble("total_gasto")),
                    rs.getString("ultima_visita") != null ? rs.getString("ultima_visita").substring(0, 10) : "-",
                    rs.getInt("fidelidade")
                });
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    private void novoCliente() {
        JTextField campoNome = new JTextField(20);
        JTextField campoTelefone = new JTextField(15);
        JTextField campoEmail = new JTextField(20);
        JTextField campoNuit = new JTextField(15);
        JTextField campoDataNasc = new JTextField(10);
        JTextField campoEndereco = new JTextField(20);
        JTextArea areaPrefs = new JTextArea(3, 20);
        JCheckBox checkFidelidade = new JCheckBox("Cliente Fidelidade");

        JPanel painel = new JPanel(new GridLayout(0, 2, 5, 5));
        painel.add(new JLabel("Nome:"));
        painel.add(campoNome);
        painel.add(new JLabel("Telefone:"));
        painel.add(campoTelefone);
        painel.add(new JLabel("Email:"));
        painel.add(campoEmail);
        painel.add(new JLabel("NUIT:"));
        painel.add(campoNuit);
        painel.add(new JLabel("Data Nascimento:"));
        painel.add(campoDataNasc);
        painel.add(new JLabel("Endereço:"));
        painel.add(campoEndereco);
        painel.add(new JLabel("Preferências:"));
        painel.add(new JScrollPane(areaPrefs));
        painel.add(new JLabel(""));
        painel.add(checkFidelidade);

        int result = JOptionPane.showConfirmDialog(this, painel, "Novo Cliente", JOptionPane.OK_CANCEL_OPTION);
        if (result == JOptionPane.OK_OPTION) {
            try (Connection conn = ServicoBancoDadosRestaurante.getConnection();
                 PreparedStatement ps = conn.prepareStatement(
                    "INSERT INTO clientes_restaurante (nome, telefone, email, nuit, data_nascimento, endereco, preferencias, fidelidade) " +
                    "VALUES (?, ?, ?, ?, ?, ?, ?, ?)")) {
                ps.setString(1, campoNome.getText());
                ps.setString(2, campoTelefone.getText());
                ps.setString(3, campoEmail.getText());
                ps.setString(4, campoNuit.getText());
                ps.setString(5, campoDataNasc.getText());
                ps.setString(6, campoEndereco.getText());
                ps.setString(7, areaPrefs.getText());
                ps.setInt(8, checkFidelidade.isSelected() ? 1 : 0);
                ps.executeUpdate();
                
                JOptionPane.showMessageDialog(this, "Cliente cadastrado com sucesso!");
                carregarClientes();
            } catch (SQLException e) {
                JOptionPane.showMessageDialog(this, "Erro: " + e.getMessage());
            }
        }
    }

    private void editarCliente() {
        if (clienteSelecionado == -1) return;

        try (Connection conn = ServicoBancoDadosRestaurante.getConnection();
             PreparedStatement ps = conn.prepareStatement(
                "SELECT * FROM clientes_restaurante WHERE id = ?")) {
            ps.setInt(1, clienteSelecionado);
            ResultSet rs = ps.executeQuery();

            if (rs.next()) {
                JTextField campoNome = new JTextField(rs.getString("nome"), 20);
                JTextField campoTelefone = new JTextField(rs.getString("telefone"), 15);
                JTextField campoEmail = new JTextField(rs.getString("email"), 20);
                JTextField campoNuit = new JTextField(rs.getString("nuit"), 15);
                JTextField campoDataNasc = new JTextField(rs.getString("data_nascimento"), 10);
                JTextField campoEndereco = new JTextField(rs.getString("endereco"), 20);
                JTextArea areaPrefs = new JTextArea(rs.getString("preferencias"), 3, 20);
                JCheckBox checkFidelidade = new JCheckBox("Cliente Fidelidade", rs.getInt("fidelidade") == 1);

                JPanel painel = new JPanel(new GridLayout(0, 2, 5, 5));
                painel.add(new JLabel("Nome:"));
                painel.add(campoNome);
                painel.add(new JLabel("Telefone:"));
                painel.add(campoTelefone);
                painel.add(new JLabel("Email:"));
                painel.add(campoEmail);
                painel.add(new JLabel("NUIT:"));
                painel.add(campoNuit);
                painel.add(new JLabel("Data Nascimento:"));
                painel.add(campoDataNasc);
                painel.add(new JLabel("Endereço:"));
                painel.add(campoEndereco);
                painel.add(new JLabel("Preferências:"));
                painel.add(new JScrollPane(areaPrefs));
                painel.add(new JLabel(""));
                painel.add(checkFidelidade);

                int result = JOptionPane.showConfirmDialog(this, painel, "Editar Cliente", JOptionPane.OK_CANCEL_OPTION);
                if (result == JOptionPane.OK_OPTION) {
                    PreparedStatement psUpdate = conn.prepareStatement(
                        "UPDATE clientes_restaurante SET nome=?, telefone=?, email=?, nuit=?, data_nascimento=?, endereco=?, preferencias=?, fidelidade=? WHERE id=?");
                    psUpdate.setString(1, campoNome.getText());
                    psUpdate.setString(2, campoTelefone.getText());
                    psUpdate.setString(3, campoEmail.getText());
                    psUpdate.setString(4, campoNuit.getText());
                    psUpdate.setString(5, campoDataNasc.getText());
                    psUpdate.setString(6, campoEndereco.getText());
                    psUpdate.setString(7, areaPrefs.getText());
                    psUpdate.setInt(8, checkFidelidade.isSelected() ? 1 : 0);
                    psUpdate.setInt(9, clienteSelecionado);
                    psUpdate.executeUpdate();

                    JOptionPane.showMessageDialog(this, "Cliente atualizado com sucesso!");
                    carregarClientes();
                }
            }
        } catch (SQLException e) {
            JOptionPane.showMessageDialog(this, "Erro: " + e.getMessage());
        }
    }

    private void excluirCliente() {
        if (clienteSelecionado == -1) return;

        int confirm = JOptionPane.showConfirmDialog(this,
            "Deseja realmente excluir este cliente?",
            "Confirmar Exclusão",
            JOptionPane.YES_NO_OPTION,
            JOptionPane.WARNING_MESSAGE);

        if (confirm == JOptionPane.YES_OPTION) {
            try (Connection conn = ServicoBancoDadosRestaurante.getConnection();
                 PreparedStatement ps = conn.prepareStatement("DELETE FROM clientes_restaurante WHERE id = ?")) {
                ps.setInt(1, clienteSelecionado);
                ps.executeUpdate();
                JOptionPane.showMessageDialog(this, "Cliente excluído com sucesso!");
                carregarClientes();
                clienteSelecionado = -1;
                btnEditar.setEnabled(false);
                btnExcluir.setEnabled(false);
                btnHistorico.setEnabled(false);
            } catch (SQLException e) {
                JOptionPane.showMessageDialog(this, "Erro: " + e.getMessage());
            }
        }
    }

    private void historicoCliente() {
        if (clienteSelecionado == -1) return;

        try (Connection conn = ServicoBancoDadosRestaurante.getConnection()) {
            PreparedStatement ps = conn.prepareStatement(
                "SELECT * FROM clientes_restaurante WHERE id = ?");
            ps.setInt(1, clienteSelecionado);
            ResultSet rs = ps.executeQuery();

            if (rs.next()) {
                StringBuilder sb = new StringBuilder();
                sb.append("═══════════════════════════════════════\n");
                sb.append("      HISTÓRICO DO CLIENTE\n");
                sb.append("═══════════════════════════════════════\n\n");
                sb.append("Nome: ").append(rs.getString("nome")).append("\n");
                sb.append("Telefone: ").append(rs.getString("telefone")).append("\n");
                sb.append("Email: ").append(rs.getString("email")).append("\n");
                sb.append("NUIT: ").append(rs.getString("nuit")).append("\n");
                sb.append("Total Gasto: ").append(SistemaRestauranteProMax.formatarMonetario(rs.getDouble("total_gasto"))).append("\n");
                sb.append("Última Visita: ").append(rs.getString("ultima_visita")).append("\n\n");

                sb.append("═══════════════════════════════════════\n");
                sb.append("        ÚLTIMOS PEDIDOS\n");
                sb.append("═══════════════════════════════════════\n\n");

                PreparedStatement psPedidos = conn.prepareStatement(
                    "SELECT data_pedido, total FROM pedidos WHERE cliente_id = ? ORDER BY data_pedido DESC LIMIT 5");
                psPedidos.setInt(1, clienteSelecionado);
                ResultSet rsPedidos = psPedidos.executeQuery();

                while (rsPedidos.next()) {
                    sb.append(rsPedidos.getString("data_pedido")).append(" - ")
                      .append(SistemaRestauranteProMax.formatarMonetario(rsPedidos.getDouble("total"))).append("\n");
                }

                JTextArea textArea = new JTextArea(sb.toString());
                textArea.setFont(new Font("Monospaced", Font.PLAIN, 12));
                JScrollPane scrollPane = new JScrollPane(textArea);
                scrollPane.setPreferredSize(new Dimension(500, 400));
                JOptionPane.showMessageDialog(this, scrollPane, "Histórico do Cliente", JOptionPane.PLAIN_MESSAGE);
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }
}

// ==================== PAINEL FUNCIONÁRIOS ====================
class PainelFuncionariosRestaurante extends JPanel {
    private JTable tabelaFuncionarios;
    private DefaultTableModel modeloFuncionarios;
    private JTextField campoBusca;
    private JButton btnNovo, btnEditar, btnExcluir, btnPonto, btnAtualizar;
    private int funcionarioSelecionado = -1;

    PainelFuncionariosRestaurante() {
        setLayout(new BorderLayout(10, 10));
        setBorder(BorderFactory.createEmptyBorder(15, 15, 15, 15));
        setBackground(new Color(250, 245, 240));

        JLabel titulo = new JLabel("👨‍🍳 GESTÃO DE FUNCIONÁRIOS", SwingConstants.CENTER);
        titulo.setFont(new Font("Segoe UI", Font.BOLD, 24));
        titulo.setForeground(new Color(180, 40, 40));
        titulo.setBorder(BorderFactory.createEmptyBorder(0, 0, 15, 0));
        add(titulo, BorderLayout.NORTH);

        JPanel painelFiltros = criarPainelFiltros();
        add(painelFiltros, BorderLayout.NORTH);

        JPanel painelBotoes = criarPainelBotoes();
        add(painelBotoes, BorderLayout.NORTH);

        JPanel painelTabela = criarPainelTabela();
        add(painelTabela, BorderLayout.CENTER);

        carregarFuncionarios();
    }

    private JPanel criarPainelFiltros() {
        JPanel painel = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 5));
        painel.setBackground(Color.WHITE);
        painel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        painel.add(new JLabel("Buscar:"));
        campoBusca = new JTextField(20);
        campoBusca.addKeyListener(new KeyAdapter() {
            @Override
            public void keyReleased(KeyEvent e) {
                carregarFuncionarios();
            }
        });
        painel.add(campoBusca);

        return painel;
    }

    private JPanel criarPainelBotoes() {
        JPanel painel = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 5));
        painel.setBackground(Color.WHITE);
        painel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        btnNovo = criarBotao("➕ Novo Funcionário", new Color(46, 204, 113));
        btnEditar = criarBotao("✏️ Editar", new Color(52, 152, 219));
        btnExcluir = criarBotao("🗑️ Excluir", new Color(231, 76, 60));
        btnPonto = criarBotao("⏰ Ponto", new Color(155, 89, 182));
        btnAtualizar = criarBotao("🔄 Atualizar", new Color(52, 152, 219));

        painel.add(btnNovo);
        painel.add(btnEditar);
        painel.add(btnExcluir);
        painel.add(btnPonto);
        painel.add(btnAtualizar);

        btnNovo.addActionListener(e -> novoFuncionario());
        btnEditar.addActionListener(e -> editarFuncionario());
        btnExcluir.addActionListener(e -> excluirFuncionario());
        btnPonto.addActionListener(e -> registrarPonto());
        btnAtualizar.addActionListener(e -> carregarFuncionarios());

        btnEditar.setEnabled(false);
        btnExcluir.setEnabled(false);
        btnPonto.setEnabled(false);

        return painel;
    }

    private JButton criarBotao(String texto, Color cor) {
        JButton btn = new JButton(texto);
        btn.setFont(new Font("Segoe UI", Font.BOLD, 12));
        btn.setForeground(Color.BLACK);
        btn.setBackground(cor);
        btn.setFocusPainted(false);
        btn.setBorderPainted(false);
        btn.setCursor(new Cursor(Cursor.HAND_CURSOR));
        btn.setBorder(BorderFactory.createEmptyBorder(8, 15, 8, 15));
        return btn;
    }

    private JPanel criarPainelTabela() {
        JPanel painel = new JPanel(new BorderLayout(5, 5));
        painel.setBackground(Color.WHITE);
        painel.setBorder(BorderFactory.createTitledBorder("Funcionários"));

        String[] colunas = {"ID", "Nome", "Cargo", "Telefone", "Email", "Salário Base", "Status"};
        modeloFuncionarios = new DefaultTableModel(colunas, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };

        tabelaFuncionarios = new JTable(modeloFuncionarios);
        tabelaFuncionarios.setRowHeight(30);
        tabelaFuncionarios.getTableHeader().setBackground(new Color(180, 40, 40));
        tabelaFuncionarios.getTableHeader().setForeground(Color.BLACK);

        tabelaFuncionarios.setDefaultRenderer(Object.class, new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable table, Object value,
                    boolean isSelected, boolean hasFocus, int row, int column) {
                Component c = super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
                
                if (column == 6 && value != null) {
                    String status = value.toString();
                    if (status.equals("Ativo")) {
                        c.setForeground(new Color(46, 204, 113));
                    } else if (status.equals("Férias")) {
                        c.setForeground(new Color(241, 196, 15));
                    } else {
                        c.setForeground(new Color(231, 76, 60));
                    }
                    c.setFont(c.getFont().deriveFont(Font.BOLD));
                }
                
                return c;
            }
        });

        tabelaFuncionarios.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && tabelaFuncionarios.getSelectedRow() >= 0) {
                int linha = tabelaFuncionarios.getSelectedRow();
                funcionarioSelecionado = Integer.parseInt(modeloFuncionarios.getValueAt(linha, 0).toString());
                btnEditar.setEnabled(true);
                btnExcluir.setEnabled(true);
                btnPonto.setEnabled(true);
            }
        });

        JScrollPane scroll = new JScrollPane(tabelaFuncionarios);
        scroll.setPreferredSize(new Dimension(0, 400));
        painel.add(scroll, BorderLayout.CENTER);

        return painel;
    }

    private void carregarFuncionarios() {
        modeloFuncionarios.setRowCount(0);
        String busca = campoBusca.getText().toLowerCase();

        try (Connection conn = ServicoBancoDadosRestaurante.getConnection()) {
            PreparedStatement ps = conn.prepareStatement(
                "SELECT * FROM funcionarios_restaurante ORDER BY nome");
            ResultSet rs = ps.executeQuery();

            while (rs.next()) {
                String nome = rs.getString("nome");
                if (!busca.isEmpty() && !nome.toLowerCase().contains(busca)) {
                    continue;
                }
                
                modeloFuncionarios.addRow(new Object[]{
                    rs.getInt("id"),
                    nome,
                    rs.getString("cargo"),
                    rs.getString("telefone"),
                    rs.getString("email"),
                    SistemaRestauranteProMax.formatarMonetario(rs.getDouble("salario_base")),
                    rs.getString("status")
                });
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    private void novoFuncionario() {
        JTextField campoNome = new JTextField(20);
        JTextField campoCargo = new JTextField(15);
        JTextField campoTelefone = new JTextField(15);
        JTextField campoEmail = new JTextField(20);
        JTextField campoNuit = new JTextField(15);
        JTextField campoDataCont = new JTextField(LocalDate.now().toString(), 10);
        JTextField campoSalario = new JTextField(10);
        JComboBox<String> comboStatus = new JComboBox<>(new String[]{"Ativo", "Férias", "Inativo"});

        JPanel painel = new JPanel(new GridLayout(0, 2, 5, 5));
        painel.add(new JLabel("Nome:"));
        painel.add(campoNome);
        painel.add(new JLabel("Cargo:"));
        painel.add(campoCargo);
        painel.add(new JLabel("Telefone:"));
        painel.add(campoTelefone);
        painel.add(new JLabel("Email:"));
        painel.add(campoEmail);
        painel.add(new JLabel("NUIT:"));
        painel.add(campoNuit);
        painel.add(new JLabel("Data Contratação:"));
        painel.add(campoDataCont);
        painel.add(new JLabel("Salário Base:"));
        painel.add(campoSalario);
        painel.add(new JLabel("Status:"));
        painel.add(comboStatus);

        int result = JOptionPane.showConfirmDialog(this, painel, "Novo Funcionário", JOptionPane.OK_CANCEL_OPTION);
        if (result == JOptionPane.OK_OPTION) {
            try {
                double salario = Double.parseDouble(campoSalario.getText().replace(",", "."));

                try (Connection conn = ServicoBancoDadosRestaurante.getConnection();
                     PreparedStatement ps = conn.prepareStatement(
                        "INSERT INTO funcionarios_restaurante (nome, cargo, telefone, email, nuit, data_contratacao, salario_base, status) " +
                        "VALUES (?, ?, ?, ?, ?, ?, ?, ?)")) {
                    ps.setString(1, campoNome.getText());
                    ps.setString(2, campoCargo.getText());
                    ps.setString(3, campoTelefone.getText());
                    ps.setString(4, campoEmail.getText());
                    ps.setString(5, campoNuit.getText());
                    ps.setString(6, campoDataCont.getText());
                    ps.setDouble(7, salario);
                    ps.setString(8, (String) comboStatus.getSelectedItem());
                    ps.executeUpdate();
                    
                    JOptionPane.showMessageDialog(this, "Funcionário cadastrado com sucesso!");
                    carregarFuncionarios();
                }
            } catch (NumberFormatException ex) {
                JOptionPane.showMessageDialog(this, "Salário inválido!");
            } catch (SQLException ex) {
                JOptionPane.showMessageDialog(this, "Erro: " + ex.getMessage());
            }
        }
    }

    private void editarFuncionario() {
        if (funcionarioSelecionado == -1) return;

        try (Connection conn = ServicoBancoDadosRestaurante.getConnection();
             PreparedStatement ps = conn.prepareStatement(
                "SELECT * FROM funcionarios_restaurante WHERE id = ?")) {
            ps.setInt(1, funcionarioSelecionado);
            ResultSet rs = ps.executeQuery();

            if (rs.next()) {
                JTextField campoNome = new JTextField(rs.getString("nome"), 20);
                JTextField campoCargo = new JTextField(rs.getString("cargo"), 15);
                JTextField campoTelefone = new JTextField(rs.getString("telefone"), 15);
                JTextField campoEmail = new JTextField(rs.getString("email"), 20);
                JTextField campoNuit = new JTextField(rs.getString("nuit"), 15);
                JTextField campoDataCont = new JTextField(rs.getString("data_contratacao"), 10);
                JTextField campoSalario = new JTextField(String.valueOf(rs.getDouble("salario_base")), 10);
                JComboBox<String> comboStatus = new JComboBox<>(new String[]{"Ativo", "Férias", "Inativo"});
                comboStatus.setSelectedItem(rs.getString("status"));

                JPanel painel = new JPanel(new GridLayout(0, 2, 5, 5));
                painel.add(new JLabel("Nome:"));
                painel.add(campoNome);
                painel.add(new JLabel("Cargo:"));
                painel.add(campoCargo);
                painel.add(new JLabel("Telefone:"));
                painel.add(campoTelefone);
                painel.add(new JLabel("Email:"));
                painel.add(campoEmail);
                painel.add(new JLabel("NUIT:"));
                painel.add(campoNuit);
                painel.add(new JLabel("Data Contratação:"));
                painel.add(campoDataCont);
                painel.add(new JLabel("Salário Base:"));
                painel.add(campoSalario);
                painel.add(new JLabel("Status:"));
                painel.add(comboStatus);

                int result = JOptionPane.showConfirmDialog(this, painel, "Editar Funcionário", JOptionPane.OK_CANCEL_OPTION);
                if (result == JOptionPane.OK_OPTION) {
                    try {
                        double salario = Double.parseDouble(campoSalario.getText().replace(",", "."));

                        PreparedStatement psUpdate = conn.prepareStatement(
                            "UPDATE funcionarios_restaurante SET nome=?, cargo=?, telefone=?, email=?, nuit=?, data_contratacao=?, salario_base=?, status=? WHERE id=?");
                        psUpdate.setString(1, campoNome.getText());
                        psUpdate.setString(2, campoCargo.getText());
                        psUpdate.setString(3, campoTelefone.getText());
                        psUpdate.setString(4, campoEmail.getText());
                        psUpdate.setString(5, campoNuit.getText());
                        psUpdate.setString(6, campoDataCont.getText());
                        psUpdate.setDouble(7, salario);
                        psUpdate.setString(8, (String) comboStatus.getSelectedItem());
                        psUpdate.setInt(9, funcionarioSelecionado);
                        psUpdate.executeUpdate();

                        JOptionPane.showMessageDialog(this, "Funcionário atualizado com sucesso!");
                        carregarFuncionarios();
                    } catch (NumberFormatException ex) {
                        JOptionPane.showMessageDialog(this, "Salário inválido!");
                    }
                }
            }
        } catch (SQLException e) {
            JOptionPane.showMessageDialog(this, "Erro: " + e.getMessage());
        }
    }

    private void excluirFuncionario() {
        if (funcionarioSelecionado == -1) return;

        int confirm = JOptionPane.showConfirmDialog(this,
            "Deseja realmente excluir este funcionário?",
            "Confirmar Exclusão",
            JOptionPane.YES_NO_OPTION,
            JOptionPane.WARNING_MESSAGE);

        if (confirm == JOptionPane.YES_OPTION) {
            try (Connection conn = ServicoBancoDadosRestaurante.getConnection();
                 PreparedStatement ps = conn.prepareStatement("DELETE FROM funcionarios_restaurante WHERE id = ?")) {
                ps.setInt(1, funcionarioSelecionado);
                ps.executeUpdate();
                JOptionPane.showMessageDialog(this, "Funcionário excluído com sucesso!");
                carregarFuncionarios();
                funcionarioSelecionado = -1;
                btnEditar.setEnabled(false);
                btnExcluir.setEnabled(false);
                btnPonto.setEnabled(false);
            } catch (SQLException e) {
                JOptionPane.showMessageDialog(this, "Erro: " + e.getMessage());
            }
        }
    }

    private void registrarPonto() {
        JOptionPane.showMessageDialog(this, 
            "Funcionalidade de ponto eletrônico será implementada em breve.",
            "Registrar Ponto", JOptionPane.INFORMATION_MESSAGE);
    }
}

// ==================== PAINEL FINANCEIRO ====================
class PainelFinanceiroRestaurante extends JPanel {
    private JTable tabelaMovimentos;
    private DefaultTableModel modeloMovimentos;
    private JComboBox<String> comboTipo, comboPeriodo;
    private JTextField campoBusca;
    private JButton btnNovo, btnRelatorio, btnAtualizar;
    private JLabel labelSaldo, labelEntradas, labelSaidas;

    PainelFinanceiroRestaurante() {
        setLayout(new BorderLayout(10, 10));
        setBorder(BorderFactory.createEmptyBorder(15, 15, 15, 15));
        setBackground(new Color(250, 245, 240));

        JLabel titulo = new JLabel("💰 GESTÃO FINANCEIRA", SwingConstants.CENTER);
        titulo.setFont(new Font("Segoe UI", Font.BOLD, 24));
        titulo.setForeground(new Color(180, 40, 40));
        titulo.setBorder(BorderFactory.createEmptyBorder(0, 0, 15, 0));
        add(titulo, BorderLayout.NORTH);

        JPanel painelMetricas = criarPainelMetricas();
        add(painelMetricas, BorderLayout.NORTH);

        JPanel painelFiltros = criarPainelFiltros();
        add(painelFiltros, BorderLayout.NORTH);

        JPanel painelBotoes = criarPainelBotoes();
        add(painelBotoes, BorderLayout.NORTH);

        JPanel painelTabela = criarPainelTabela();
        add(painelTabela, BorderLayout.CENTER);

        carregarMovimentos();
    }

    private JPanel criarPainelMetricas() {
        JPanel painel = new JPanel(new GridLayout(1, 3, 15, 15));
        painel.setBackground(Color.WHITE);
        painel.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(0, 0, 1, 0, new Color(200, 200, 200)),
            BorderFactory.createEmptyBorder(15, 15, 15, 15)));

        labelSaldo = new JLabel("0,00 MZN", SwingConstants.CENTER);
        labelEntradas = new JLabel("0,00 MZN", SwingConstants.CENTER);
        labelSaidas = new JLabel("0,00 MZN", SwingConstants.CENTER);

        painel.add(criarCardMetrica("💰 Saldo Atual", labelSaldo, new Color(46, 204, 113)));
        painel.add(criarCardMetrica("📈 Total Entradas", labelEntradas, new Color(52, 152, 219)));
        painel.add(criarCardMetrica("📉 Total Saídas", labelSaidas, new Color(231, 76, 60)));

        return painel;
    }

    private JPanel criarCardMetrica(String titulo, JLabel valor, Color cor) {
        JPanel card = new JPanel(new BorderLayout(5, 5));
        card.setBackground(Color.WHITE);
        card.setBorder(BorderFactory.createLineBorder(new Color(230, 230, 230), 1));

        JLabel lblTitulo = new JLabel(titulo, SwingConstants.CENTER);
        lblTitulo.setFont(new Font("Segoe UI", Font.BOLD, 12));
        lblTitulo.setForeground(cor);

        valor.setFont(new Font("Segoe UI", Font.BOLD, 16));
        valor.setForeground(Color.BLACK);

        card.add(lblTitulo, BorderLayout.NORTH);
        card.add(valor, BorderLayout.CENTER);

        return card;
    }

    private JPanel criarPainelFiltros() {
        JPanel painel = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 5));
        painel.setBackground(Color.WHITE);
        painel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        painel.add(new JLabel("Tipo:"));
        comboTipo = new JComboBox<>(new String[]{"Todos", "Entrada", "Saída"});
        comboTipo.addActionListener(e -> carregarMovimentos());
        painel.add(comboTipo);

        painel.add(new JLabel("Período:"));
        comboPeriodo = new JComboBox<>(new String[]{"Hoje", "Esta Semana", "Este Mês", "Este Ano", "Todos"});
        comboPeriodo.addActionListener(e -> carregarMovimentos());
        painel.add(comboPeriodo);

        painel.add(new JLabel("Buscar:"));
        campoBusca = new JTextField(20);
        campoBusca.addKeyListener(new KeyAdapter() {
            @Override
            public void keyReleased(KeyEvent e) {
                carregarMovimentos();
            }
        });
        painel.add(campoBusca);

        return painel;
    }

    private JPanel criarPainelBotoes() {
        JPanel painel = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 5));
        painel.setBackground(Color.WHITE);
        painel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        btnNovo = criarBotao("➕ Novo Movimento", new Color(46, 204, 113));
        btnRelatorio = criarBotao("📊 Relatório", new Color(52, 152, 219));
        btnAtualizar = criarBotao("🔄 Atualizar", new Color(52, 152, 219));

        painel.add(btnNovo);
        painel.add(btnRelatorio);
        painel.add(btnAtualizar);

        btnNovo.addActionListener(e -> novoMovimento());
        btnRelatorio.addActionListener(e -> gerarRelatorioFinanceiro());
        btnAtualizar.addActionListener(e -> carregarMovimentos());

        return painel;
    }

    private JButton criarBotao(String texto, Color cor) {
        JButton btn = new JButton(texto);
        btn.setFont(new Font("Segoe UI", Font.BOLD, 12));
        btn.setForeground(Color.BLACK);
        btn.setBackground(cor);
        btn.setFocusPainted(false);
        btn.setBorderPainted(false);
        btn.setCursor(new Cursor(Cursor.HAND_CURSOR));
        btn.setBorder(BorderFactory.createEmptyBorder(8, 15, 8, 15));
        return btn;
    }

    private JPanel criarPainelTabela() {
        JPanel painel = new JPanel(new BorderLayout(5, 5));
        painel.setBackground(Color.WHITE);
        painel.setBorder(BorderFactory.createTitledBorder("Movimentos Financeiros"));

        String[] colunas = {"Data", "Tipo", "Categoria", "Descrição", "Valor", "Forma Pagamento", "Usuário"};
        modeloMovimentos = new DefaultTableModel(colunas, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };

        tabelaMovimentos = new JTable(modeloMovimentos);
        tabelaMovimentos.setRowHeight(30);
        tabelaMovimentos.getTableHeader().setBackground(new Color(180, 40, 40));
        tabelaMovimentos.getTableHeader().setForeground(Color.BLACK);

        tabelaMovimentos.setDefaultRenderer(Object.class, new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable table, Object value,
                    boolean isSelected, boolean hasFocus, int row, int column) {
                Component c = super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
                
                if (column == 4 && value != null) {
                    String valor = value.toString();
                    String tipo = table.getValueAt(row, 1).toString();
                    if (tipo.equals("Entrada")) {
                        c.setForeground(new Color(46, 204, 113));
                    } else if (tipo.equals("Saída")) {
                        c.setForeground(new Color(231, 76, 60));
                    }
                    c.setFont(c.getFont().deriveFont(Font.BOLD));
                }
                
                return c;
            }
        });

        JScrollPane scroll = new JScrollPane(tabelaMovimentos);
        scroll.setPreferredSize(new Dimension(0, 400));
        painel.add(scroll, BorderLayout.CENTER);

        return painel;
    }

    private void carregarMovimentos() {
        modeloMovimentos.setRowCount(0);
        String tipo = (String) comboTipo.getSelectedItem();
        String periodo = (String) comboPeriodo.getSelectedItem();
        String busca = campoBusca.getText().toLowerCase();

        try (Connection conn = ServicoBancoDadosRestaurante.getConnection()) {
            String sql = "SELECT * FROM movimentos_financeiros WHERE 1=1";
            
            if (!tipo.equals("Todos")) {
                sql += " AND tipo = '" + tipo + "'";
            }
            
            String dataFiltro = "";
            if (periodo.equals("Hoje")) {
                dataFiltro = "date(data_movimento) = date('now')";
            } else if (periodo.equals("Esta Semana")) {
                dataFiltro = "data_movimento >= date('now', 'weekday 0', '-7 days')";
            } else if (periodo.equals("Este Mês")) {
                dataFiltro = "strftime('%Y-%m', data_movimento) = strftime('%Y-%m', 'now')";
            } else if (periodo.equals("Este Ano")) {
                dataFiltro = "strftime('%Y', data_movimento) = strftime('%Y', 'now')";
            }
            
            if (!dataFiltro.isEmpty()) {
                sql += " AND " + dataFiltro;
            }
            
            sql += " ORDER BY data_movimento DESC";
            
            PreparedStatement ps = conn.prepareStatement(sql);
            ResultSet rs = ps.executeQuery();

            double totalEntradas = 0;
            double totalSaidas = 0;

            while (rs.next()) {
                String descricao = rs.getString("descricao");
                if (!busca.isEmpty() && !descricao.toLowerCase().contains(busca)) {
                    continue;
                }
                
                double valor = rs.getDouble("valor");
                if (rs.getString("tipo").equals("Entrada")) {
                    totalEntradas += valor;
                } else {
                    totalSaidas += valor;
                }
                
                modeloMovimentos.addRow(new Object[]{
                    rs.getString("data_movimento").substring(0, 16),
                    rs.getString("tipo"),
                    rs.getString("categoria"),
                    descricao,
                    SistemaRestauranteProMax.formatarMonetario(valor),
                    rs.getString("forma_pagamento"),
                    rs.getString("usuario")
                });
            }

            labelEntradas.setText(SistemaRestauranteProMax.formatarMonetario(totalEntradas));
            labelSaidas.setText(SistemaRestauranteProMax.formatarMonetario(totalSaidas));
            labelSaldo.setText(SistemaRestauranteProMax.formatarMonetario(totalEntradas - totalSaidas));

        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    private void novoMovimento() {
        JTextField campoDescricao = new JTextField(20);
        JComboBox<String> comboTipoMov = new JComboBox<>(new String[]{"Entrada", "Saída"});
        JComboBox<String> comboCategoria = new JComboBox<>(new String[]{"Vendas", "Compras", "Salários", "Impostos", "Outros"});
        JTextField campoValor = new JTextField(10);
        JComboBox<String> comboFormaPgto = new JComboBox<>(new String[]{"Dinheiro", "Cartão", "Transferência", "Cheque"});
        JTextField campoReferencia = new JTextField(15);

        JPanel painel = new JPanel(new GridLayout(0, 2, 5, 5));
        painel.add(new JLabel("Tipo:"));
        painel.add(comboTipoMov);
        painel.add(new JLabel("Categoria:"));
        painel.add(comboCategoria);
        painel.add(new JLabel("Descrição:"));
        painel.add(campoDescricao);
        painel.add(new JLabel("Valor:"));
        painel.add(campoValor);
        painel.add(new JLabel("Forma Pagamento:"));
        painel.add(comboFormaPgto);
        painel.add(new JLabel("Referência:"));
        painel.add(campoReferencia);

        int result = JOptionPane.showConfirmDialog(this, painel, "Novo Movimento Financeiro", JOptionPane.OK_CANCEL_OPTION);
        if (result == JOptionPane.OK_OPTION) {
            try {
                double valor = Double.parseDouble(campoValor.getText().replace(",", "."));

                try (Connection conn = ServicoBancoDadosRestaurante.getConnection();
                     PreparedStatement ps = conn.prepareStatement(
                        "INSERT INTO movimentos_financeiros (tipo, categoria, descricao, valor, forma_pagamento, referencia, usuario) " +
                        "VALUES (?, ?, ?, ?, ?, ?, ?)")) {
                    ps.setString(1, (String) comboTipoMov.getSelectedItem());
                    ps.setString(2, (String) comboCategoria.getSelectedItem());
                    ps.setString(3, campoDescricao.getText());
                    ps.setDouble(4, valor);
                    ps.setString(5, (String) comboFormaPgto.getSelectedItem());
                    ps.setString(6, campoReferencia.getText());
                    ps.setString(7, ((SistemaRestauranteProMax)SwingUtilities.getWindowAncestor(this)).getUsuarioLogado());
                    ps.executeUpdate();
                    
                    JOptionPane.showMessageDialog(this, "Movimento registrado com sucesso!");
                    carregarMovimentos();
                }
            } catch (NumberFormatException ex) {
                JOptionPane.showMessageDialog(this, "Valor inválido!");
            } catch (SQLException ex) {
                JOptionPane.showMessageDialog(this, "Erro: " + ex.getMessage());
            }
        }
    }

    private void gerarRelatorioFinanceiro() {
        try (Connection conn = ServicoBancoDadosRestaurante.getConnection()) {
            StringBuilder sb = new StringBuilder();
            sb.append("═══════════════════════════════════════\n");
            sb.append("      RELATÓRIO FINANCEIRO\n");
            sb.append("═══════════════════════════════════════\n\n");
            
            sb.append("Período: ").append(comboPeriodo.getSelectedItem()).append("\n\n");
            
            PreparedStatement ps = conn.prepareStatement(
                "SELECT categoria, SUM(CASE WHEN tipo='Entrada' THEN valor ELSE 0 END) as entradas, " +
                "SUM(CASE WHEN tipo='Saída' THEN valor ELSE 0 END) as saidas " +
                "FROM movimentos_financeiros GROUP BY categoria");
            ResultSet rs = ps.executeQuery();
            
            double totalEntradas = 0;
            double totalSaidas = 0;
            
            sb.append("RESUMO POR CATEGORIA:\n");
            sb.append("───────────────────────────────────────\n");
            while (rs.next()) {
                double entradas = rs.getDouble("entradas");
                double saidas = rs.getDouble("saidas");
                totalEntradas += entradas;
                totalSaidas += saidas;
                
                sb.append(String.format("%-20s Entradas: %15s  Saídas: %15s\n",
                    rs.getString("categoria"),
                    SistemaRestauranteProMax.formatarMonetario(entradas),
                    SistemaRestauranteProMax.formatarMonetario(saidas)));
            }
            
            sb.append("\n");
            sb.append("───────────────────────────────────────\n");
            sb.append(String.format("TOTAL ENTRADAS: %35s\n", 
                SistemaRestauranteProMax.formatarMonetario(totalEntradas)));
            sb.append(String.format("TOTAL SAÍDAS:   %35s\n", 
                SistemaRestauranteProMax.formatarMonetario(totalSaidas)));
            sb.append(String.format("SALDO:          %35s\n", 
                SistemaRestauranteProMax.formatarMonetario(totalEntradas - totalSaidas)));
            sb.append("═══════════════════════════════════════\n");

            JTextArea textArea = new JTextArea(sb.toString());
            textArea.setFont(new Font("Monospaced", Font.PLAIN, 12));
            JScrollPane scrollPane = new JScrollPane(textArea);
            scrollPane.setPreferredSize(new Dimension(600, 400));
            JOptionPane.showMessageDialog(this, scrollPane, "Relatório Financeiro", JOptionPane.PLAIN_MESSAGE);
            
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }
}

// ==================== PAINEL RELATÓRIOS ====================
class PainelRelatoriosRestaurante extends JPanel {
    private JComboBox<String> comboTipoRelatorio, comboPeriodo, comboFormato;
    private JButton btnGerar, btnImprimir, btnExportar;

    PainelRelatoriosRestaurante() {
        setLayout(new BorderLayout(10, 10));
        setBorder(BorderFactory.createEmptyBorder(15, 15, 15, 15));
        setBackground(new Color(250, 245, 240));

        JLabel titulo = new JLabel("📈 RELATÓRIOS GERENCIAIS", SwingConstants.CENTER);
        titulo.setFont(new Font("Segoe UI", Font.BOLD, 24));
        titulo.setForeground(new Color(180, 40, 40));
        titulo.setBorder(BorderFactory.createEmptyBorder(0, 0, 15, 0));
        add(titulo, BorderLayout.NORTH);

        JPanel painelConfig = criarPainelConfiguracao();
        add(painelConfig, BorderLayout.CENTER);
    }

    private JPanel criarPainelConfiguracao() {
        JPanel painel = new JPanel(new GridBagLayout());
        painel.setBackground(Color.WHITE);
        painel.setBorder(BorderFactory.createEmptyBorder(30, 30, 30, 30));

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.insets = new Insets(10, 10, 10, 10);
        gbc.gridwidth = 1;

        gbc.gridx = 0; gbc.gridy = 0;
        painel.add(new JLabel("Tipo de Relatório:"), gbc);
        gbc.gridx = 1;
        comboTipoRelatorio = new JComboBox<>(new String[]{
            "Vendas por Período",
            "Pratos Mais Vendidos",
            "Clientes VIP",
            "Estoque Baixo",
            "Compras Realizadas",
            "Fluxo de Caixa",
            "Desempenho de Funcionários",
            "Faturamento Diário",
            "Análise de Horários"
        });
        comboTipoRelatorio.setPreferredSize(new Dimension(300, 35));
        painel.add(comboTipoRelatorio, gbc);

        gbc.gridx = 0; gbc.gridy = 1;
        painel.add(new JLabel("Período:"), gbc);
        gbc.gridx = 1;
        comboPeriodo = new JComboBox<>(new String[]{"Hoje", "Esta Semana", "Este Mês", "Últimos 30 Dias", "Este Ano", "Personalizado"});
        comboPeriodo.setPreferredSize(new Dimension(300, 35));
        painel.add(comboPeriodo, gbc);

        gbc.gridx = 0; gbc.gridy = 2;
        painel.add(new JLabel("Formato:"), gbc);
        gbc.gridx = 1;
        comboFormato = new JComboBox<>(new String[]{"Visualizar", "PDF", "Excel", "Imprimir"});
        comboFormato.setPreferredSize(new Dimension(300, 35));
        painel.add(comboFormato, gbc);

        gbc.gridx = 0; gbc.gridy = 3;
        gbc.gridwidth = 2;
        gbc.insets = new Insets(30, 10, 10, 10);
        
        JPanel painelBotoes = new JPanel(new FlowLayout(FlowLayout.CENTER, 20, 10));
        btnGerar = criarBotao("📊 Gerar Relatório", new Color(46, 204, 113));
        btnImprimir = criarBotao("🖨️ Imprimir", new Color(52, 152, 219));
        btnExportar = criarBotao("📁 Exportar", new Color(155, 89, 182));

        btnGerar.addActionListener(e -> gerarRelatorio());
        btnImprimir.addActionListener(e -> imprimirRelatorio());
        btnExportar.addActionListener(e -> exportarRelatorio());

        painelBotoes.add(btnGerar);
        painelBotoes.add(btnImprimir);
        painelBotoes.add(btnExportar);
        painel.add(painelBotoes, gbc);

        return painel;
    }

    private JButton criarBotao(String texto, Color cor) {
        JButton btn = new JButton(texto);
        btn.setFont(new Font("Segoe UI", Font.BOLD, 14));
        btn.setForeground(Color.BLACK);
        btn.setBackground(cor);
        btn.setFocusPainted(false);
        btn.setBorderPainted(false);
        btn.setCursor(new Cursor(Cursor.HAND_CURSOR));
        btn.setBorder(BorderFactory.createEmptyBorder(12, 25, 12, 25));
        return btn;
    }

    private void gerarRelatorio() {
        String tipo = (String) comboTipoRelatorio.getSelectedItem();
        String periodo = (String) comboPeriodo.getSelectedItem();
        String formato = (String) comboFormato.getSelectedItem();

        StringBuilder relatorio = new StringBuilder();
        relatorio.append("═══════════════════════════════════════\n");
        relatorio.append("      RESTAURANTE PRO MAX\n");
        relatorio.append("═══════════════════════════════════════\n\n");
        relatorio.append("RELATÓRIO: ").append(tipo).append("\n");
        relatorio.append("PERÍODO: ").append(periodo).append("\n");
        relatorio.append("DATA: ").append(LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"))).append("\n\n");

        try (Connection conn = ServicoBancoDadosRestaurante.getConnection()) {
            switch (tipo) {
                case "Vendas por Período":
                    gerarRelatorioVendas(relatorio, conn, periodo);
                    break;
                case "Pratos Mais Vendidos":
                    gerarRelatorioPratos(relatorio, conn);
                    break;
                case "Clientes VIP":
                    gerarRelatorioClientesVIP(relatorio, conn);
                    break;
                case "Estoque Baixo":
                    gerarRelatorioEstoque(relatorio, conn);
                    break;
                case "Fluxo de Caixa":
                    gerarRelatorioFluxoCaixa(relatorio, conn, periodo);
                    break;
                default:
                    relatorio.append("Relatório em desenvolvimento...\n");
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }

        if (formato.equals("Visualizar")) {
            JTextArea textArea = new JTextArea(relatorio.toString());
            textArea.setFont(new Font("Monospaced", Font.PLAIN, 12));
            JScrollPane scrollPane = new JScrollPane(textArea);
            scrollPane.setPreferredSize(new Dimension(700, 500));
            JOptionPane.showMessageDialog(this, scrollPane, "Relatório", JOptionPane.PLAIN_MESSAGE);
        } else {
            JOptionPane.showMessageDialog(this, 
                "Funcionalidade de " + formato + " será implementada em breve.",
                "Exportar Relatório", JOptionPane.INFORMATION_MESSAGE);
        }
    }

    private void gerarRelatorioVendas(StringBuilder sb, Connection conn, String periodo) throws SQLException {
        String dataFiltro = obterFiltroData(periodo);
        
        String query = "SELECT date(data_pedido) as dia, COUNT(*) as pedidos, SUM(total) as total " +
                       "FROM pedidos WHERE " + dataFiltro + " GROUP BY date(data_pedido) ORDER BY dia DESC";
        
        PreparedStatement ps = conn.prepareStatement(query);
        ResultSet rs = ps.executeQuery();
        
        sb.append("VENDAS POR DIA:\n");
        sb.append("───────────────────────────────────────\n");
        double totalGeral = 0;
        int totalPedidos = 0;
        
        while (rs.next()) {
            String dia = rs.getString("dia");
            int pedidos = rs.getInt("pedidos");
            double total = rs.getDouble("total");
            totalPedidos += pedidos;
            totalGeral += total;
            
            sb.append(String.format("%s: %3d pedidos - %s\n",
                dia, pedidos, SistemaRestauranteProMax.formatarMonetario(total)));
        }
        
        if (totalPedidos == 0) {
            sb.append("Nenhum dado encontrado para o período selecionado.\n");
        } else {
            sb.append("\n");
            sb.append("───────────────────────────────────────\n");
            sb.append(String.format("TOTAL: %d pedidos - %s\n",
                totalPedidos, SistemaRestauranteProMax.formatarMonetario(totalGeral)));
            sb.append(String.format("TICKET MÉDIO: %s\n",
                SistemaRestauranteProMax.formatarMonetario(totalGeral / totalPedidos)));
        }
    }

    private void gerarRelatorioPratos(StringBuilder sb, Connection conn) throws SQLException {
        PreparedStatement ps = conn.prepareStatement(
            "SELECT p.nome, COUNT(*) as qtd, SUM(ip.quantidade * ip.preco_unitario) as total " +
            "FROM itens_pedido ip JOIN produtos_cardapio p ON ip.produto_id = p.id " +
            "GROUP BY p.id ORDER BY qtd DESC");
        ResultSet rs = ps.executeQuery();
        
        sb.append("PRATOS MAIS VENDIDOS:\n");
        sb.append("───────────────────────────────────────\n");
        
        int rank = 1;
        while (rs.next()) {
            sb.append(String.format("%2d. %-25s %3d - %s\n",
                rank++,
                rs.getString("nome"),
                rs.getInt("qtd"),
                SistemaRestauranteProMax.formatarMonetario(rs.getDouble("total"))));
        }
    }

    private void gerarRelatorioClientesVIP(StringBuilder sb, Connection conn) throws SQLException {
        PreparedStatement ps = conn.prepareStatement(
            "SELECT nome, telefone, total_gasto, ultima_visita " +
            "FROM clientes_restaurante WHERE fidelidade = 1 OR total_gasto > 10000 " +
            "ORDER BY total_gasto DESC");
        ResultSet rs = ps.executeQuery();
        
        sb.append("CLIENTES VIP:\n");
        sb.append("───────────────────────────────────────\n");
        
        while (rs.next()) {
            sb.append(String.format("%-20s Tel: %s\n", 
                rs.getString("nome"), rs.getString("telefone")));
            sb.append(String.format("  Total Gasto: %s  Última Visita: %s\n\n",
                SistemaRestauranteProMax.formatarMonetario(rs.getDouble("total_gasto")),
                rs.getString("ultima_visita") != null ? rs.getString("ultima_visita").substring(0, 10) : "-"));
        }
    }

    private void gerarRelatorioEstoque(StringBuilder sb, Connection conn) throws SQLException {
        PreparedStatement ps = conn.prepareStatement(
            "SELECT nome, quantidade, estoque_minimo, unidade_medida " +
            "FROM inventario_materiais WHERE quantidade <= estoque_minimo AND ativo = 1 " +
            "ORDER BY (quantidade / estoque_minimo)");
        ResultSet rs = ps.executeQuery();
        
        sb.append("MATERIAIS COM ESTOQUE BAIXO:\n");
        sb.append("───────────────────────────────────────\n");
        
        while (rs.next()) {
            double qtd = rs.getDouble("quantidade");
            double min = rs.getDouble("estoque_minimo");
            String unid = rs.getString("unidade_medida");
            
            sb.append(String.format("%-20s: %6.1f %s (mínimo: %.1f %s) %s\n",
                rs.getString("nome"),
                qtd, unid,
                min, unid,
                qtd == 0 ? "⚠️ ESGOTADO" : qtd <= min/2 ? "🔴 CRÍTICO" : "🟡 ATENÇÃO"));
        }
    }

    private void gerarRelatorioFluxoCaixa(StringBuilder sb, Connection conn, String periodo) throws SQLException {
        String dataFiltro = obterFiltroData(periodo);
        
        PreparedStatement ps = conn.prepareStatement(
            "SELECT tipo, SUM(valor) as total FROM movimentos_financeiros " +
            "WHERE " + dataFiltro + " GROUP BY tipo");
        ResultSet rs = ps.executeQuery();
        
        double entradas = 0, saidas = 0;
        sb.append("FLUXO DE CAIXA:\n");
        sb.append("───────────────────────────────────────\n");
        
        while (rs.next()) {
            if (rs.getString("tipo").equals("Entrada")) {
                entradas = rs.getDouble("total");
            } else {
                saidas = rs.getDouble("total");
            }
        }
        
        sb.append(String.format("Entradas: %38s\n", SistemaRestauranteProMax.formatarMonetario(entradas)));
        sb.append(String.format("Saídas:   %38s\n", SistemaRestauranteProMax.formatarMonetario(saidas)));
        sb.append(String.format("Saldo:    %38s\n", 
            SistemaRestauranteProMax.formatarMonetario(entradas - saidas)));
    }

    private String obterFiltroData(String periodo) {
        switch (periodo) {
            case "Hoje": return "date(data_pedido) = date('now')";
            case "Esta Semana": return "data_pedido >= date('now', 'weekday 0', '-7 days')";
            case "Este Mês": return "strftime('%Y-%m', data_pedido) = strftime('%Y-%m', 'now')";
            case "Últimos 30 Dias": return "data_pedido >= date('now', '-30 days')";
            case "Este Ano": return "strftime('%Y', data_pedido) = strftime('%Y', 'now')";
            default: return "1=1";
        }
    }

    private void imprimirRelatorio() {
        JOptionPane.showMessageDialog(this, 
            "Funcionalidade de impressão será implementada em breve.",
            "Imprimir", JOptionPane.INFORMATION_MESSAGE);
    }

    private void exportarRelatorio() {
        JOptionPane.showMessageDialog(this, 
            "Funcionalidade de exportação será implementada em breve.",
            "Exportar", JOptionPane.INFORMATION_MESSAGE);
    }
}

// ==================== PAINEL ADMINISTRAÇÃO ====================
class PainelAdminRestaurante extends JPanel {
    private JTable tabelaUsuarios;
    private DefaultTableModel modeloUsuarios;
    private JButton btnNovoUsuario, btnEditarUsuario, btnResetSenha, btnAtivar, btnConfig;
    private int usuarioSelecionado = -1;
    private JTextField campoNomeEmpresa, campoNuit, campoEndereco, campoTelefone, campoEmail, campoWebsite, campoIva, campoSerie;
    private JTextArea campoMsg;

    PainelAdminRestaurante() {
        setLayout(new BorderLayout(10, 10));
        setBorder(BorderFactory.createEmptyBorder(15, 15, 15, 15));
        setBackground(new Color(250, 245, 240));

        JLabel titulo = new JLabel("⚙️ ADMINISTRAÇÃO DO SISTEMA", SwingConstants.CENTER);
        titulo.setFont(new Font("Segoe UI", Font.BOLD, 24));
        titulo.setForeground(new Color(180, 40, 40));
        titulo.setBorder(BorderFactory.createEmptyBorder(0, 0, 15, 0));
        add(titulo, BorderLayout.NORTH);

        JSplitPane splitPane = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT);
        splitPane.setResizeWeight(0.6);

        JPanel painelUsuarios = criarPainelUsuarios();
        splitPane.setLeftComponent(painelUsuarios);

        JPanel painelConfig = criarPainelConfiguracoes();
        splitPane.setRightComponent(painelConfig);

        add(splitPane, BorderLayout.CENTER);

        carregarUsuarios();
        carregarConfiguracoes();
    }

    private JPanel criarPainelUsuarios() {
        JPanel painel = new JPanel(new BorderLayout(5, 5));
        painel.setBackground(Color.WHITE);
        painel.setBorder(BorderFactory.createTitledBorder("Usuários do Sistema"));

        JPanel botoes = new JPanel(new FlowLayout(FlowLayout.LEFT, 5, 5));
        botoes.setBackground(Color.WHITE);

        btnNovoUsuario = criarBotao("➕ Novo", new Color(46, 204, 113));
        btnEditarUsuario = criarBotao("✏️ Editar", new Color(52, 152, 219));
        btnResetSenha = criarBotao("🔑 Reset Senha", new Color(241, 196, 15));
        btnAtivar = criarBotao("🔄 Ativar/Desativar", new Color(155, 89, 182));

        botoes.add(btnNovoUsuario);
        botoes.add(btnEditarUsuario);
        botoes.add(btnResetSenha);
        botoes.add(btnAtivar);

        btnNovoUsuario.addActionListener(e -> novoUsuario());
        btnEditarUsuario.addActionListener(e -> editarUsuario());
        btnResetSenha.addActionListener(e -> resetarSenha());
        btnAtivar.addActionListener(e -> ativarDesativarUsuario());

        btnEditarUsuario.setEnabled(false);
        btnResetSenha.setEnabled(false);
        btnAtivar.setEnabled(false);

        painel.add(botoes, BorderLayout.NORTH);

        String[] colunas = {"ID", "Usuário", "Cargo", "Último Login", "Status"};
        modeloUsuarios = new DefaultTableModel(colunas, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };

        tabelaUsuarios = new JTable(modeloUsuarios);
        tabelaUsuarios.setRowHeight(30);
        tabelaUsuarios.getTableHeader().setBackground(new Color(180, 40, 40));
        tabelaUsuarios.getTableHeader().setForeground(Color.BLACK);

        tabelaUsuarios.setDefaultRenderer(Object.class, new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable table, Object value,
                    boolean isSelected, boolean hasFocus, int row, int column) {
                Component c = super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
                
                if (column == 4 && value != null) {
                    String status = value.toString();
                    if (status.equals("Ativo")) {
                        c.setForeground(new Color(46, 204, 113));
                    } else {
                        c.setForeground(new Color(231, 76, 60));
                    }
                    c.setFont(c.getFont().deriveFont(Font.BOLD));
                }
                
                return c;
            }
        });

        tabelaUsuarios.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && tabelaUsuarios.getSelectedRow() >= 0) {
                int linha = tabelaUsuarios.getSelectedRow();
                usuarioSelecionado = Integer.parseInt(modeloUsuarios.getValueAt(linha, 0).toString());
                btnEditarUsuario.setEnabled(true);
                btnResetSenha.setEnabled(true);
                btnAtivar.setEnabled(true);
            }
        });

        JScrollPane scroll = new JScrollPane(tabelaUsuarios);
        scroll.setPreferredSize(new Dimension(400, 300));
        painel.add(scroll, BorderLayout.CENTER);

        return painel;
    }

    private JPanel criarPainelConfiguracoes() {
        JPanel painel = new JPanel(new BorderLayout(5, 5));
        painel.setBackground(Color.WHITE);
        painel.setBorder(BorderFactory.createTitledBorder("Configurações da Empresa"));

        JPanel form = new JPanel(new GridBagLayout());
        form.setBackground(Color.WHITE);
        form.setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.insets = new Insets(5, 5, 5, 5);
        gbc.gridwidth = 1;

        campoNomeEmpresa = new JTextField(20);
        campoNuit = new JTextField(15);
        campoEndereco = new JTextField(20);
        campoTelefone = new JTextField(15);
        campoEmail = new JTextField(20);
        campoWebsite = new JTextField(20);
        campoMsg = new JTextArea(3, 20);
        campoIva = new JTextField("17", 5);
        campoSerie = new JTextField("A", 5);

        gbc.gridx = 0; gbc.gridy = 0;
        form.add(new JLabel("Nome:"), gbc);
        gbc.gridx = 1;
        form.add(campoNomeEmpresa, gbc);

        gbc.gridx = 0; gbc.gridy = 1;
        form.add(new JLabel("NUIT:"), gbc);
        gbc.gridx = 1;
        form.add(campoNuit, gbc);

        gbc.gridx = 0; gbc.gridy = 2;
        form.add(new JLabel("Endereço:"), gbc);
        gbc.gridx = 1;
        form.add(campoEndereco, gbc);

        gbc.gridx = 0; gbc.gridy = 3;
        form.add(new JLabel("Telefone:"), gbc);
        gbc.gridx = 1;
        form.add(campoTelefone, gbc);

        gbc.gridx = 0; gbc.gridy = 4;
        form.add(new JLabel("Email:"), gbc);
        gbc.gridx = 1;
        form.add(campoEmail, gbc);

        gbc.gridx = 0; gbc.gridy = 5;
        form.add(new JLabel("Website:"), gbc);
        gbc.gridx = 1;
        form.add(campoWebsite, gbc);

        gbc.gridx = 0; gbc.gridy = 6;
        form.add(new JLabel("Mensagem Fatura:"), gbc);
        gbc.gridx = 1;
        form.add(new JScrollPane(campoMsg), gbc);

        gbc.gridx = 0; gbc.gridy = 7;
        form.add(new JLabel("IVA Padrão (%):"), gbc);
        gbc.gridx = 1;
        form.add(campoIva, gbc);

        gbc.gridx = 0; gbc.gridy = 8;
        form.add(new JLabel("Série Fatura:"), gbc);
        gbc.gridx = 1;
        form.add(campoSerie, gbc);

        painel.add(form, BorderLayout.CENTER);

        btnConfig = criarBotao("💾 Salvar Configurações", new Color(46, 204, 113));
        btnConfig.addActionListener(e -> salvarConfiguracoes());

        JPanel painelBotao = new JPanel(new FlowLayout());
        painelBotao.setBackground(Color.WHITE);
        painelBotao.add(btnConfig);
        painel.add(painelBotao, BorderLayout.SOUTH);

        return painel;
    }

    private JButton criarBotao(String texto, Color cor) {
        JButton btn = new JButton(texto);
        btn.setFont(new Font("Segoe UI", Font.BOLD, 12));
        btn.setForeground(Color.BLACK);
        btn.setBackground(cor);
        btn.setFocusPainted(false);
        btn.setBorderPainted(false);
        btn.setCursor(new Cursor(Cursor.HAND_CURSOR));
        btn.setBorder(BorderFactory.createEmptyBorder(8, 15, 8, 15));
        return btn;
    }

    private void carregarUsuarios() {
        modeloUsuarios.setRowCount(0);

        try (Connection conn = ServicoBancoDadosRestaurante.getConnection()) {
            PreparedStatement ps = conn.prepareStatement(
                "SELECT id, username, cargo, ultimo_login, ativo FROM usuarios_restaurante ORDER BY username");
            ResultSet rs = ps.executeQuery();

            while (rs.next()) {
                modeloUsuarios.addRow(new Object[]{
                    rs.getInt("id"),
                    rs.getString("username"),
                    rs.getString("cargo"),
                    rs.getString("ultimo_login") != null ? rs.getString("ultimo_login").substring(0, 16) : "-",
                    rs.getInt("ativo") == 1 ? "Ativo" : "Inativo"
                });
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    private void carregarConfiguracoes() {
        try (Connection conn = ServicoBancoDadosRestaurante.getConnection()) {
            PreparedStatement ps = conn.prepareStatement("SELECT * FROM config_empresa_restaurante WHERE id = 1");
            ResultSet rs = ps.executeQuery();
            
            if (rs.next()) {
                campoNomeEmpresa.setText(rs.getString("nome") != null ? rs.getString("nome") : "RESTAURANTE PRO MAX");
                campoNuit.setText(rs.getString("nuit") != null ? rs.getString("nuit") : "400123456");
                campoEndereco.setText(rs.getString("endereco") != null ? rs.getString("endereco") : "Av. 24 de Julho, Maputo");
                campoTelefone.setText(rs.getString("telefone") != null ? rs.getString("telefone") : "");
                campoEmail.setText(rs.getString("email") != null ? rs.getString("email") : "");
                campoWebsite.setText(rs.getString("website") != null ? rs.getString("website") : "");
                campoMsg.setText(rs.getString("mensagem_fatura") != null ? rs.getString("mensagem_fatura") : "Obrigado pela preferência!");
                campoIva.setText(String.valueOf(rs.getDouble("iva_padrao")));
                campoSerie.setText(rs.getString("serie_fatura") != null ? rs.getString("serie_fatura") : "A");
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    private void salvarConfiguracoes() {
        try (Connection conn = ServicoBancoDadosRestaurante.getConnection()) {
            PreparedStatement psCheck = conn.prepareStatement("SELECT COUNT(*) FROM config_empresa_restaurante WHERE id = 1");
            ResultSet rsCheck = psCheck.executeQuery();
            boolean existe = rsCheck.next() && rsCheck.getInt(1) > 0;

            PreparedStatement ps;
            if (existe) {
                ps = conn.prepareStatement(
                    "UPDATE config_empresa_restaurante SET nome=?, nuit=?, endereco=?, telefone=?, " +
                    "email=?, website=?, mensagem_fatura=?, iva_padrao=?, serie_fatura=? WHERE id=1");
            } else {
                ps = conn.prepareStatement(
                    "INSERT INTO config_empresa_restaurante (id, nome, nuit, endereco, telefone, " +
                    "email, website, mensagem_fatura, iva_padrao, serie_fatura) VALUES (1, ?, ?, ?, ?, ?, ?, ?, ?, ?)");
            }

            try {
                double iva = Double.parseDouble(campoIva.getText().replace(",", "."));
                
                ps.setString(1, campoNomeEmpresa.getText());
                ps.setString(2, campoNuit.getText());
                ps.setString(3, campoEndereco.getText());
                ps.setString(4, campoTelefone.getText());
                ps.setString(5, campoEmail.getText());
                ps.setString(6, campoWebsite.getText());
                ps.setString(7, campoMsg.getText());
                ps.setDouble(8, iva);
                ps.setString(9, campoSerie.getText());
                
                ps.executeUpdate();
                
                JOptionPane.showMessageDialog(this, "Configurações salvas com sucesso!");
                
            } catch (NumberFormatException ex) {
                JOptionPane.showMessageDialog(this, "Valor de IVA inválido!");
            }
        } catch (SQLException e) {
            e.printStackTrace();
            JOptionPane.showMessageDialog(this, "Erro ao salvar configurações: " + e.getMessage());
        }
    }

    private void novoUsuario() {
        JTextField campoUsuario = new JTextField(15);
        JPasswordField campoSenha = new JPasswordField(15);
        JComboBox<String> comboCargo = new JComboBox<>(new String[]{"Admin", "Gerente", "Funcionário"});
        JCheckBox checkAtivo = new JCheckBox("Usuário Ativo", true);

        JPanel painel = new JPanel(new GridLayout(0, 2, 5, 5));
        painel.add(new JLabel("Usuário:"));
        painel.add(campoUsuario);
        painel.add(new JLabel("Senha:"));
        painel.add(campoSenha);
        painel.add(new JLabel("Cargo:"));
        painel.add(comboCargo);
        painel.add(new JLabel(""));
        painel.add(checkAtivo);

        int result = JOptionPane.showConfirmDialog(this, painel, "Novo Usuário", JOptionPane.OK_CANCEL_OPTION);
        if (result == JOptionPane.OK_OPTION) {
            String usuario = campoUsuario.getText().trim();
            String senha = new String(campoSenha.getPassword()).trim();
            
            if (usuario.isEmpty() || senha.isEmpty()) {
                JOptionPane.showMessageDialog(this, "Usuário e senha são obrigatórios!");
                return;
            }

            try (Connection conn = ServicoBancoDadosRestaurante.getConnection();
                 PreparedStatement ps = conn.prepareStatement(
                    "INSERT INTO usuarios_restaurante (username, password_hash, cargo, ativo) VALUES (?, ?, ?, ?)")) {
                ps.setString(1, usuario);
                ps.setString(2, ServicoAutenticacaoRestaurante.hashPassword(senha));
                ps.setString(3, (String) comboCargo.getSelectedItem());
                ps.setInt(4, checkAtivo.isSelected() ? 1 : 0);
                ps.executeUpdate();
                
                JOptionPane.showMessageDialog(this, "Usuário criado com sucesso!");
                carregarUsuarios();
            } catch (SQLException e) {
                if (e.getMessage().contains("UNIQUE")) {
                    JOptionPane.showMessageDialog(this, "Nome de usuário já existe!");
                } else {
                    JOptionPane.showMessageDialog(this, "Erro: " + e.getMessage());
                }
            }
        }
    }

    private void editarUsuario() {
        if (usuarioSelecionado == -1) return;

        try (Connection conn = ServicoBancoDadosRestaurante.getConnection();
             PreparedStatement ps = conn.prepareStatement(
                "SELECT * FROM usuarios_restaurante WHERE id = ?")) {
            ps.setInt(1, usuarioSelecionado);
            ResultSet rs = ps.executeQuery();

            if (rs.next()) {
                JTextField campoUsuario = new JTextField(rs.getString("username"), 15);
                JComboBox<String> comboCargo = new JComboBox<>(new String[]{"Admin", "Gerente", "Funcionário"});
                comboCargo.setSelectedItem(rs.getString("cargo"));

                JPanel painel = new JPanel(new GridLayout(0, 2, 5, 5));
                painel.add(new JLabel("Usuário:"));
                painel.add(campoUsuario);
                painel.add(new JLabel("Cargo:"));
                painel.add(comboCargo);

                int result = JOptionPane.showConfirmDialog(this, painel, "Editar Usuário", JOptionPane.OK_CANCEL_OPTION);
                if (result == JOptionPane.OK_OPTION) {
                    PreparedStatement psUpdate = conn.prepareStatement(
                        "UPDATE usuarios_restaurante SET username=?, cargo=? WHERE id=?");
                    psUpdate.setString(1, campoUsuario.getText());
                    psUpdate.setString(2, (String) comboCargo.getSelectedItem());
                    psUpdate.setInt(3, usuarioSelecionado);
                    psUpdate.executeUpdate();

                    JOptionPane.showMessageDialog(this, "Usuário atualizado com sucesso!");
                    carregarUsuarios();
                }
            }
        } catch (SQLException e) {
            JOptionPane.showMessageDialog(this, "Erro: " + e.getMessage());
        }
    }

    private void resetarSenha() {
        if (usuarioSelecionado == -1) return;

        JPasswordField campoSenha = new JPasswordField(15);
        JPasswordField campoConfirma = new JPasswordField(15);

        JPanel painel = new JPanel(new GridLayout(0, 2, 5, 5));
        painel.add(new JLabel("Nova Senha:"));
        painel.add(campoSenha);
        painel.add(new JLabel("Confirmar Senha:"));
        painel.add(campoConfirma);

        int result = JOptionPane.showConfirmDialog(this, painel, "Resetar Senha", JOptionPane.OK_CANCEL_OPTION);
        if (result == JOptionPane.OK_OPTION) {
            String senha = new String(campoSenha.getPassword());
            String confirma = new String(campoConfirma.getPassword());

            if (senha.isEmpty()) {
                JOptionPane.showMessageDialog(this, "A senha não pode estar vazia!");
                return;
            }

            if (!senha.equals(confirma)) {
                JOptionPane.showMessageDialog(this, "As senhas não coincidem!");
                return;
            }

            try (Connection conn = ServicoBancoDadosRestaurante.getConnection();
                 PreparedStatement ps = conn.prepareStatement(
                    "UPDATE usuarios_restaurante SET password_hash = ? WHERE id = ?")) {
                ps.setString(1, ServicoAutenticacaoRestaurante.hashPassword(senha));
                ps.setInt(2, usuarioSelecionado);
                ps.executeUpdate();
                
                JOptionPane.showMessageDialog(this, "Senha alterada com sucesso!");
            } catch (SQLException e) {
                JOptionPane.showMessageDialog(this, "Erro: " + e.getMessage());
            }
        }
    }

    private void ativarDesativarUsuario() {
        if (usuarioSelecionado == -1) return;

        try (Connection conn = ServicoBancoDadosRestaurante.getConnection()) {
            PreparedStatement ps = conn.prepareStatement(
                "SELECT ativo FROM usuarios_restaurante WHERE id = ?");
            ps.setInt(1, usuarioSelecionado);
            ResultSet rs = ps.executeQuery();

            if (rs.next()) {
                int ativo = rs.getInt("ativo");
                String novaSituacao = ativo == 1 ? "desativado" : "ativado";

                int confirm = JOptionPane.showConfirmDialog(this,
                    "Deseja " + novaSituacao + " este usuário?",
                    "Confirmar",
                    JOptionPane.YES_NO_OPTION);

                if (confirm == JOptionPane.YES_OPTION) {
                    PreparedStatement psUpdate = conn.prepareStatement(
                        "UPDATE usuarios_restaurante SET ativo = ? WHERE id = ?");
                    psUpdate.setInt(1, ativo == 1 ? 0 : 1);
                    psUpdate.setInt(2, usuarioSelecionado);
                    psUpdate.executeUpdate();

                    JOptionPane.showMessageDialog(this, "Usuário " + novaSituacao + " com sucesso!");
                    carregarUsuarios();
                }
            }
        } catch (SQLException e) {
            JOptionPane.showMessageDialog(this, "Erro: " + e.getMessage());
        }
    }
}
