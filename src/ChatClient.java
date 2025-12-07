import java.io.*;
import java.net.*;
import java.util.Scanner;

public class ChatClient {
    private static final String SERVER_IP = "localhost";
    private static final int SERVER_PORT = 12345;

    public static void main(String[] args) {
        try {
            Socket socket = new Socket(SERVER_IP, SERVER_PORT);
            System.out.println("Da ket noi den Server Chat!");

            // Luong doc tin nhan tu Server
            Thread readerThread = new Thread(new IncomingReader(socket));
            readerThread.start();

            PrintWriter out = new PrintWriter(socket.getOutputStream(), true);
            Scanner scanner = new Scanner(System.in);

            while (true) {
                String input = scanner.nextLine();
                out.println(input);

                // Neu nguoi dung go 'bye' -> thoat Client
                if (input.equalsIgnoreCase("bye")) {
                    System.out.println("Dang ngat ket noi...");
                    break;
                }
            }

            socket.close();
            // Doi 1 xiu cho luong doc ket thuc (optional)
            System.exit(0);

        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private static class IncomingReader implements Runnable {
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
                    System.out.println(message);
                }
            } catch (SocketException se) {
                // Socket dong thi khong bao loi nua
                System.out.println("Da ngat ket noi voi Server.");
            } catch (IOException e) {
                e.printStackTrace();
            }
        }
    }
}