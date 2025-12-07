import java.io.*;
import java.net.*;
import java.util.*;

public class ChatServer {
    private static final int PORT = 12345;
    // Map lưu client đang online: User -> Thread
    private static Map<String, ClientHandler> clients = new HashMap<>();
    // Map lưu nhóm chat
    private static Map<String, Set<String>> groups = new HashMap<>();
    // Map lưu tài khoản đã đăng ký (trong file): User -> Password
    private static Map<String, String> usersDB = new HashMap<>();
    private static final String USER_FILE = "users.txt";

    public static void main(String[] args) {
        loadUsers(); // Load danh sach tai khoan tu file
        System.out.println(">>> SERVER DANG KHOI DONG TAI PORT " + PORT + "...");
        try (ServerSocket serverSocket = new ServerSocket(PORT)) {
            while (true) {
                Socket clientSocket = serverSocket.accept();
                System.out.println(">>> Co ket noi moi!");
                new ClientHandler(clientSocket).start();
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    // --- PHAN QUAN LY FILE USER ---
    private static void loadUsers() {
        File file = new File(USER_FILE);
        if (!file.exists()) return;
        try (BufferedReader br = new BufferedReader(new FileReader(file))) {
            String line;
            while ((line = br.readLine()) != null) {
                String[] parts = line.split(":");
                if (parts.length == 2) {
                    usersDB.put(parts[0], parts[1]);
                }
            }
        } catch (IOException e) {
            System.out.println("Loi doc file user: " + e.getMessage());
        }
    }

    private static synchronized void saveUser(String username, String password) {
        usersDB.put(username, password);
        try (BufferedWriter bw = new BufferedWriter(new FileWriter(USER_FILE, true))) {
            bw.write(username + ":" + password);
            bw.newLine();
        } catch (IOException e) {
            System.out.println("Loi ghi file user: " + e.getMessage());
        }
    }

    // --- PHAN XU LY CLIENT ---
    private static class ClientHandler extends Thread {
        private Socket socket;
        private PrintWriter out;
        private BufferedReader in;
        private String username;

        public ClientHandler(Socket socket) {
            this.socket = socket;
        }

        public void run() {
            try {
                in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
                out = new PrintWriter(socket.getOutputStream(), true);

                out.println("--- CHAO MUNG DEN VOI CHAT SERVER ---");
                out.println("Cu phap: /register [user] [pass] HOAC /login [user] [pass]");

                // 1. GIAI DOAN XAC THUC (Login/Register)
                while (true) {
                    String request = in.readLine();
                    if (request == null) return; // Client ngat dot ngot

                    if (request.startsWith("/register")) {
                        handleRegister(request);
                    } else if (request.startsWith("/login")) {
                        if (handleLogin(request)) {
                            break; // Dang nhap thanh cong -> thoat vong lap de chat
                        }
                    } else if (request.equalsIgnoreCase("bye")) {
                        out.println("Tam biet!");
                        socket.close();
                        return;
                    } else {
                        out.println("Vui long dang nhap hoac dang ky truoc.");
                    }
                }

                // 2. GIAI DOAN CHAT
                System.out.println(">>> User [" + username + "] da online.");
                broadcast("Server: [" + username + "] da tham gia phong chat!", null);

                String message;
                while ((message = in.readLine()) != null) {
                    if (message.equalsIgnoreCase("bye")) {
                        out.println("Ban da ngat ket noi.");
                        break; // Thoat vong lap chat
                    } else if (message.startsWith("/private")) {
                        handlePrivateMessage(message);
                    } else if (message.startsWith("/create")) {
                        handleCreateGroup(message);
                    } else if (message.startsWith("/join")) {
                        handleJoinGroup(message);
                    } else if (message.startsWith("/group")) {
                        handleGroupMessage(message);
                    } else {
                        broadcast("[" + username + "]: " + message, this);
                    }
                }

            } catch (IOException e) {
                System.out.println(username + " mat ket noi.");
            } finally {
                if (username != null) {
                    synchronized (clients) {
                        clients.remove(username);
                    }
                    broadcast("Server: [" + username + "] da roi phong chat.", null);
                }
                try { socket.close(); } catch (IOException e) {}
            }
        }

        // --- LOGIC DANG KY / DANG NHAP ---
        private void handleRegister(String request) {
            String[] parts = request.split(" ");
            if (parts.length < 3) {
                out.println("Loi: Sai cu phap. Dung: /register [user] [pass]");
                return;
            }
            String newUser = parts[1];
            String newPass = parts[2];

            synchronized (usersDB) {
                if (usersDB.containsKey(newUser)) {
                    out.println("Loi: Tai khoan da ton tai.");
                } else {
                    saveUser(newUser, newPass);
                    out.println("Dang ky thanh cong! Hay dung /login de dang nhap.");
                }
            }
        }

        private boolean handleLogin(String request) {
            String[] parts = request.split(" ");
            if (parts.length < 3) {
                out.println("Loi: Sai cu phap. Dung: /login [user] [pass]");
                return false;
            }
            String user = parts[1];
            String pass = parts[2];

            // Kiem tra DB
            if (!usersDB.containsKey(user) || !usersDB.get(user).equals(pass)) {
                out.println("Loi: Sai tai khoan hoac mat khau.");
                return false;
            }

            // Kiem tra xem co dang online khong
            synchronized (clients) {
                if (clients.containsKey(user)) {
                    out.println("Loi: Tai khoan nay dang duoc su dung o noi khac.");
                    return false;
                }
                clients.put(user, this);
            }

            this.username = user;
            out.println("Dang nhap thanh cong! Bat dau chat (go 'bye' de thoat).");
            return true;
        }

        // --- LOGIC CHAT (Giu nguyen) ---
        private void broadcast(String msg, ClientHandler sender) {
            synchronized (clients) {
                for (ClientHandler client : clients.values()) {
                    if (client != sender) {
                        client.sendMessage(msg);
                    }
                }
            }
        }

        private void handlePrivateMessage(String message) {
            String[] parts = message.split(" ", 3);
            if (parts.length < 3) return;
            String targetUser = parts[1];
            String msgContent = parts[2];

            ClientHandler target = clients.get(targetUser);
            if (target != null) {
                target.sendMessage("[Rieng tu tu " + username + "]: " + msgContent);
                this.sendMessage("[Rieng tu toi " + targetUser + "]: " + msgContent);
            } else {
                this.sendMessage("User " + targetUser + " khong online.");
            }
        }

        private void handleCreateGroup(String message) {
            String[] parts = message.split(" ");
            if (parts.length < 2) return;
            String groupName = parts[1];

            groups.putIfAbsent(groupName, new HashSet<>());
            groups.get(groupName).add(username);
            this.sendMessage("Tao/Tham gia nhom [" + groupName + "] thanh cong.");
        }

        private void handleJoinGroup(String message) {
            String[] parts = message.split(" ");
            if (parts.length < 2) return;
            String groupName = parts[1];
            if (groups.containsKey(groupName)) {
                groups.get(groupName).add(username);
                this.sendMessage("Tham gia nhom [" + groupName + "] thanh cong.");
            } else {
                this.sendMessage("Nhom khong ton tai.");
            }
        }

        private void handleGroupMessage(String message) {
            String[] parts = message.split(" ", 3);
            if (parts.length < 3) return;
            String groupName = parts[1];
            String msgContent = parts[2];
            if (groups.containsKey(groupName) && groups.get(groupName).contains(username)) {
                Set<String> members = groups.get(groupName);
                for (String member : members) {
                    if (!member.equals(username)) {
                        ClientHandler client = clients.get(member);
                        if (client != null) client.sendMessage("[Nhom " + groupName + "] " + username + ": " + msgContent);
                    }
                }
            } else {
                this.sendMessage("Ban chua vao nhom nay.");
            }
        }

        public void sendMessage(String msg) {
            out.println(msg);
        }
    }
}