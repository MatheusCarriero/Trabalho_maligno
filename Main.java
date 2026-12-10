import java.io.EOFException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Scanner;

public class Main {

    public static void main(String[] args) {
        int porta = args.length > 0 ? Integer.parseInt(args[0]) : 5000;

        try (ServerSocket servidor = new ServerSocket(porta);
             Scanner scanner = new Scanner(System.in)) {

            System.out.println("[SERVIDOR] Iniciado na porta " + porta);
            System.out.println("[SERVIDOR] Digite DESATIVAR para encerrar.");

            AceitadoraDeConexao aceitadora = new AceitadoraDeConexao(servidor);
            aceitadora.start();

            while (scanner.hasNextLine()) {
                if (scanner.nextLine().trim().equalsIgnoreCase("DESATIVAR"))
                    break;
            }

            aceitadora.encerrar();
            aceitadora.join();
            System.out.println("[SERVIDOR] Encerrado.");

        } catch (Exception erro) {
            System.out.println("[SERVIDOR] Erro: " + erro.getMessage());
        }
    }

    // Aceita uma conexao por vez, esperando a supervisora encerrar.
    static class AceitadoraDeConexao extends Thread {
        private final ServerSocket servidor;
        private volatile Socket clienteAtual;

        public AceitadoraDeConexao(ServerSocket servidor) {
            this.servidor = servidor;
        }

        public void encerrar() {
            try {
                servidor.close();
                Socket cliente = clienteAtual;
                if (cliente != null)
                    cliente.close();
            } catch (Exception erro) {
                System.out.println("[SERVIDOR] Erro ao encerrar: " + erro.getMessage());
            }
        }

        public void run() {
            while (!servidor.isClosed()) {
                try {
                    Socket conexao = servidor.accept();
                    clienteAtual = conexao;
                    System.out.println("[SERVIDOR] Cliente conectado: " + conexao.getRemoteSocketAddress());

                    SupervisoraDeConexao supervisora = new SupervisoraDeConexao(conexao);
                    supervisora.start();
                    supervisora.join();
                    clienteAtual = null;

                } catch (SocketException erro) {
                    if (!servidor.isClosed())
                        System.out.println("[SERVIDOR] Falha na conexao: " + erro.getMessage());
                    break;
                } catch (InterruptedException erro) {
                    Thread.currentThread().interrupt();
                    break;
                } catch (Exception erro) {
                    System.out.println("[SERVIDOR] Erro na aceitadora: " + erro.getMessage());
                }
            }
        }
    }

    // Recebe pedidos do cliente conectado ate ele enviar EncerrarUso.
    static class SupervisoraDeConexao extends Thread {
        private final Socket conexao;

        public SupervisoraDeConexao(Socket conexao) {
            this.conexao = conexao;
        }

        public void run() {
            try (Socket cliente = conexao;
                 ObjectOutputStream saida = new ObjectOutputStream(cliente.getOutputStream());
                 ObjectInputStream entrada = new ObjectInputStream(cliente.getInputStream())) {

                saida.flush();
                while (true) {
                    Comunicacao pedido = (Comunicacao) entrada.readObject();

                    if (pedido instanceof EncerrarUso) {
                        System.out.println("[SERVIDOR] Cliente encerrou o uso.");
                        break;
                    }

                    try {
                        if (pedido instanceof PedidoCapacidade) {
                            int processadores = Runtime.getRuntime().availableProcessors();
                            saida.writeObject(new RespostaCapacidade(processadores));

                        } else if (pedido instanceof PedidoOrdenacao) {
                            byte[] vetor = pedido.getVetor();
                            byte[] resultado = ordenarComThreads(vetor);
                            System.out.println("[SERVIDOR] Ordenados " + vetor.length + " elementos.");
                            saida.writeObject(new OrdenacaoPronta(resultado));

                        } else if (pedido instanceof PedidoMerge) {
                            PedidoMerge merge = (PedidoMerge) pedido;
                            ThreadMisturadora misturadora = new ThreadMisturadora(
                                merge.getVetor(), merge.getSegundoVetor()
                            );
                            misturadora.start();
                            misturadora.join();
                            System.out.println("[SERVIDOR] Merge de "
                                + misturadora.getResultado().length + " elementos.");
                            saida.writeObject(new MergePronto(misturadora.getResultado()));

                        } else {
                            saida.writeObject(new ErroOperacao("Tipo de mensagem desconhecido."));
                        }
                        saida.flush();
                        saida.reset();

                    } catch (RuntimeException erro) {
                        saida.writeObject(new ErroOperacao(erro.getMessage()));
                        saida.flush();
                    }
                }

            } catch (EOFException | SocketException erro) {
                System.out.println("[SERVIDOR] Conexao finalizada.");
            } catch (InterruptedException erro) {
                Thread.currentThread().interrupt();
                System.out.println("[SERVIDOR] Operacao interrompida.");
            } catch (Exception erro) {
                System.out.println("[SERVIDOR] Erro na supervisora: " + erro.getMessage());
            }
        }
    }

    // Codigo de ordenacao aproveitado da Atividade 1.
    private static byte[] ordenarComThreads(byte[] vetor) throws InterruptedException {
        if (vetor.length == 0)
            return new byte[0];

        int processadores = Runtime.getRuntime().availableProcessors();
        int quantidadeThreads = Math.min(Math.max(1, processadores - 1), vetor.length);

        ArrayList<ThreadOrdenadora> threads = new ArrayList<>();
        ArrayList<byte[]> partesOrdenadas = new ArrayList<>();

        for (int i = 0; i < quantidadeThreads; i++) {
            int inicio = i * vetor.length / quantidadeThreads;
            int fim = (i + 1) * vetor.length / quantidadeThreads;

            ThreadOrdenadora thread = new ThreadOrdenadora(
                Arrays.copyOfRange(vetor, inicio, fim)
            );
            threads.add(thread);
            thread.start();
        }

        for (ThreadOrdenadora thread : threads) {
            thread.join();
            partesOrdenadas.add(thread.getResultado());
        }

        int rodada = 1;
        while (partesOrdenadas.size() > 1) {
            System.out.println("[SERVIDOR] Rodada local de merge " + rodada++);
            ArrayList<ThreadMisturadora> misturadoras = new ArrayList<>();
            ArrayList<byte[]> novasPartes = new ArrayList<>();

            for (int i = 0; i + 1 < partesOrdenadas.size(); i += 2) {
                ThreadMisturadora thread = new ThreadMisturadora(
                    partesOrdenadas.get(i), partesOrdenadas.get(i + 1)
                );
                misturadoras.add(thread);
                thread.start();
            }

            for (ThreadMisturadora thread : misturadoras) {
                thread.join();
                novasPartes.add(thread.getResultado());
            }

            if (partesOrdenadas.size() % 2 != 0)
                novasPartes.add(partesOrdenadas.get(partesOrdenadas.size() - 1));

            partesOrdenadas = novasPartes;
        }

        return partesOrdenadas.get(0);
    }
}
