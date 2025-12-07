import javax.swing.*;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.io.*;
import java.net.Socket;

public class ChatClientGUI extends JFrame {
    // --- CẤU HÌNH KẾT NỐI ---
    private static final String SERVER_IP = "localhost";
    private static final int SERVER_PORT = 12345;

    // --- CÁC THÀNH PHẦN GIAO DIỆN ---
    private JTextArea chatArea;   // Nơi hiện tin nhắn
    private JTextField inputField; // Nơi nhập tin nhắn
    private JButton sendButton;    // Nút gửi

    // --- BIẾN MẠNG ---
    private Socket socket;
    private PrintWriter out;

    public ChatClientGUI() {
        // 1. Cài đặt cửa sổ chính (JFrame)
        setTitle("Chat Client (Java Swing)");
        setSize(500, 400); // Kích thước: Rộng 500, Cao 400
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLocationRelativeTo(null); // Căn giữa màn hình

        // 2. Tạo bố cục (Layout)
        setLayout(new BorderLayout());

        // --- KHU VỰC HIỂN THỊ TIN NHẮN (Ở Giữa) ---
        chatArea = new JTextArea();
        chatArea.setEditable(false); // Không cho người dùng sửa nội dung chat cũ
        chatArea.setFont(new Font("Arial", Font.PLAIN, 14));
        // Thêm thanh cuộn (Scroll) nếu tin nhắn quá dài
        JScrollPane scrollPane = new JScrollPane(chatArea);
        add(scrollPane, BorderLayout.CENTER);

        // --- KHU VỰC NHẬP LIỆU (Ở Dưới đáy) ---
        JPanel bottomPanel = new JPanel(new BorderLayout());

        inputField = new JTextField();
        inputField.setFont(new Font("Arial", Font.PLAIN, 14));

        sendButton = new JButton("Gửi");
        sendButton.setFont(new Font("Arial", Font.BOLD, 14));

        bottomPanel.add(inputField, BorderLayout.CENTER);
        bottomPanel.add(sendButton, BorderLayout.EAST);

        add(bottomPanel, BorderLayout.SOUTH);

        // 3. Xử lý sự kiện (Khi bấm nút hoặc Enter)
        ActionListener sendAction = new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                sendMessage();
            }
        };

        sendButton.addActionListener(sendAction); // Bấm nút Gửi
        inputField.addActionListener(sendAction); // Bấm Enter trong ô nhập

        // 4. Hiển thị giao diện trước, rồi mới kết nối
        setVisible(true);

        // 5. Kết nối đến Server
        connectToServer();
    }

    private void connectToServer() {
        try {
            chatArea.append("Dang ket noi den Server...\n");
            socket = new Socket(SERVER_IP, SERVER_PORT);
            out = new PrintWriter(socket.getOutputStream(), true);

            // Bắt đầu luồng đọc tin nhắn từ Server
            new Thread(new IncomingReader(socket)).start();

        } catch (IOException e) {
            chatArea.append("Khong the ket noi den Server!\n");
            inputField.setEditable(false); // Khóa ô nhập nếu lỗi
        }
    }

    private void sendMessage() {
        String message = inputField.getText();
        if (!message.trim().isEmpty()) {
            out.println(message);

            chatArea.append("Toi: " + message + "\n");

            inputField.setText("");

            // Nếu gõ bye thì thoát
            if (message.equalsIgnoreCase("bye")) {
                dispose();
                System.exit(0);
            }
        }
    }

    // --- LUỒNG ĐỌC TIN NHẮN TỪ SERVER ---
    private class IncomingReader implements Runnable {
        private Socket socket;

        public IncomingReader(Socket socket) {
            this.socket = socket;
        }

        @Override
        public void run() {
            try {
                BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
                String message;
                while ((message = in.readLine()) != null) {
                    // Cập nhật giao diện (Thêm tin nhắn mới vào chatArea)
                    String finalMessage = message;
                    SwingUtilities.invokeLater(() -> {
                        chatArea.append(finalMessage + "\n");
                        // Tự động cuộn xuống dòng cuối cùng
                        chatArea.setCaretPosition(chatArea.getDocument().getLength());
                    });
                }
            } catch (IOException e) {
                SwingUtilities.invokeLater(() -> chatArea.append("Da ngat ket noi voi Server.\n"));
            }
        }
    }

    public static void main(String[] args) {
        // Chạy giao diện trong luồng sự kiện của Swing
        SwingUtilities.invokeLater(() -> {
            new ChatClientGUI();
        });
    }
}