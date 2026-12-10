import java.awt.Desktop;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Random;
import java.util.Scanner;

public class Cliente {

    public static void main(String[] args) {
        if (args.length == 0) {
            System.out.println("Uso: java Cliente IP:PORTA [IP:PORTA ...]");
            System.out.println("Exemplo: java Cliente 127.0.0.1:5000 127.0.0.1:5001");
            return;
        }

        // Tambem aceita o formato usado na primeira etapa: IP PORTA.
        if (args.length == 2 && !args[0].contains(":") && args[1].matches("\\d+"))
            args = new String[] { args[0] + ":" + args[1] };

        try (Scanner scanner = new Scanner(System.in)) {
            int quantidade = lerInteiro(scanner, "Quantidade de elementos: ", 1, Integer.MAX_VALUE);
            byte[] vetor = criarVetor(scanner, quantidade);

            ArrayList<ConexaoServidor> servidores = new ArrayList<>();
            byte[] ordenado;
            double tempoDistribuido;

            try {
                for (String endereco : args) {
                    ConexaoServidor servidor = new ConexaoServidor(endereco);
                    servidores.add(servidor);
                    System.out.println("[CLIENTE] Conectado a " + endereco);
                }

                // Consulta quantos processadores cada servidor tem disponiveis.
                for (ConexaoServidor servidor : servidores)
                    servidor.enviar(new PedidoCapacidade());

                long somaCapacidades = 0;
                for (ConexaoServidor servidor : servidores) {
                    Comunicacao resposta = servidor.receber();
                    if (!(resposta instanceof RespostaCapacidade))
                        throw new IOException("Resposta de capacidade inesperada.");

                    servidor.capacidade = Math.max(1,
                        ((RespostaCapacidade) resposta).getProcessadores());
                    somaCapacidades += servidor.capacidade;
                    System.out.println("[CLIENTE] " + servidor.endereco + ": "
                        + servidor.capacidade + " processadores");
                }

                long inicioTempo = System.nanoTime();
                ArrayList<byte[]> grupos = new ArrayList<>();
                int inicio = 0;
                long acumulado = 0;

                // Envia os pedidos antes de esperar as respostas: os servidores
                // podem trabalhar ao mesmo tempo, cada um em sua maquina.
                for (ConexaoServidor servidor : servidores) {
                    acumulado += servidor.capacidade;
                    int fim = (int) (vetor.length * acumulado / somaCapacidades);
                    byte[] parte = Arrays.copyOfRange(vetor, inicio, fim);
                    System.out.println("[CLIENTE] Enviando " + parte.length
                        + " elementos para " + servidor.endereco);
                    servidor.enviar(new PedidoOrdenacao(parte));
                    inicio = fim;
                }

                for (ConexaoServidor servidor : servidores) {
                    Comunicacao resposta = servidor.receber();
                    if (!(resposta instanceof OrdenacaoPronta))
                        throw new IOException("Resposta de ordenacao inesperada.");
                    grupos.add(resposta.getVetor());
                }

                // Os merges tambem sao solicitados aos servidores, em rodadas.
                int rodada = 1;
                while (grupos.size() > 1) {
                    int pares = grupos.size() / 2;
                    ArrayList<byte[]> novosGrupos = new ArrayList<>();
                    System.out.println("[CLIENTE] Rodada " + rodada++ + ": "
                        + pares + " merges remotos");

                    for (int i = 0; i < pares; i++) {
                        servidores.get(i).enviar(new PedidoMerge(
                            grupos.get(i * 2), grupos.get(i * 2 + 1)
                        ));
                    }

                    for (int i = 0; i < pares; i++) {
                        Comunicacao resposta = servidores.get(i).receber();
                        if (!(resposta instanceof MergePronto))
                            throw new IOException("Resposta de merge inesperada.");
                        novosGrupos.add(resposta.getVetor());
                    }

                    if (grupos.size() % 2 != 0)
                        novosGrupos.add(grupos.get(grupos.size() - 1));

                    grupos = novosGrupos;
                }

                ordenado = grupos.get(0);
                tempoDistribuido = (System.nanoTime() - inicioTempo) / 1_000_000_000.0;

            } finally {
                // Enviar esta mensagem permite liberar o servidor para outro cliente.
                for (ConexaoServidor servidor : servidores)
                    servidor.close();
            }

            // Verificacao local do resultado, sem alterar o algoritmo distribuido.
            byte[] conferencia = vetor.clone();
            Arrays.sort(conferencia);
            if (!Arrays.equals(ordenado, conferencia)) {
                System.out.println("[ERRO] O vetor recebido nao esta correto.");
                return;
            }

            System.out.println("[CLIENTE] Resultado conferido: " + ordenado.length + " elementos.");
            mostrarMenu(scanner, ordenado, tempoDistribuido);

        } catch (Exception erro) {
            System.out.println("[CLIENTE] Erro: " + erro.getMessage());
        } catch (OutOfMemoryError erro) {
            System.out.println("[CLIENTE] Memoria insuficiente para o vetor.");
        }
    }

    private static int lerInteiro(Scanner scanner, String mensagem, int minimo, int maximo) {
        while (true) {
            System.out.print(mensagem);
            try {
                int valor = Integer.parseInt(scanner.nextLine().trim());
                if (valor >= minimo && valor <= maximo)
                    return valor;
            } catch (NumberFormatException erro) {
                // O usuario pode tentar novamente.
            }
            System.out.println("Digite um numero entre " + minimo + " e " + maximo + ".");
        }
    }

    private static byte[] criarVetor(Scanner scanner, int quantidade) {
        System.out.println("1 - Digitar valores");
        System.out.println("2 - Gerar aleatoriamente");
        int opcao = lerInteiro(scanner, "Opcao: ", 1, 2);
        byte[] vetor = new byte[quantidade];

        if (opcao == 1) {
            for (int i = 0; i < quantidade; i++)
                vetor[i] = (byte) lerInteiro(scanner, "Elemento " + i + ": ", -128, 127);
        } else {
            Random random = new Random();
            for (int i = 0; i < quantidade; i++)
                vetor[i] = (byte) (random.nextInt(256) - 128);
        }
        return vetor;
    }

    private static void mostrarMenu(Scanner scanner, byte[] vetor, double tempo) {
        int opcao;
        do {
            System.out.println("\n1 - Imprimir vetor inteiro");
            System.out.println("2 - Imprimir parte do vetor");
            System.out.println("3 - Mostrar tempo distribuido");
            System.out.println("0 - Sair");
            opcao = lerInteiro(scanner, "Opcao: ", 0, 3);

            if (opcao == 1) {
                System.out.println(Arrays.toString(vetor));
            } else if (opcao == 2) {
                int primeiro = lerInteiro(scanner, "Inicio: ", 0, vetor.length - 1);
                int ultimo = lerInteiro(scanner, "Fim: ", primeiro, vetor.length - 1);
                System.out.println(Arrays.toString(Arrays.copyOfRange(vetor, primeiro, ultimo + 1)));
            } else if (opcao == 3) {
                System.out.printf("Tempo da ordenacao distribuida: %.6f s%n", tempo);
            }
        } while (opcao != 0);

        oferecerMensagemNatal(scanner);
    }

    private static void oferecerMensagemNatal(Scanner scanner) {
        System.out.print("\nDeseja ver uma mensagem de Feliz Natal? (S/N): ");
        String resposta = scanner.nextLine().trim();

        if (!resposta.equalsIgnoreCase("S") && !resposta.equalsIgnoreCase("SIM")) {
            System.out.println("Cliente encerrado.");
            return;
        }

        Path arquivo = Path.of("maligno.html").toAbsolutePath();
        if (!Files.isRegularFile(arquivo)) {
            System.out.println("Arquivo natalino nao encontrado: " + arquivo);
            return;
        }

        try {
            if (Desktop.isDesktopSupported() &&
                Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                Desktop.getDesktop().browse(arquivo.toUri());
                System.out.println("Mensagem de Natal aberta no navegador!");
            } else {
                System.out.println("Abra a mensagem no navegador: " + arquivo);
            }
        } catch (IOException | UnsupportedOperationException | SecurityException erro) {
            System.out.println("Nao foi possivel abrir o navegador: " + erro.getMessage());
            System.out.println("Abra o arquivo manualmente: " + arquivo);
        }
    }

    private static class ConexaoServidor implements AutoCloseable {
        private final Socket conexao;
        private final ObjectOutputStream saida;
        private final ObjectInputStream entrada;
        private final String endereco;
        private int capacidade;

        public ConexaoServidor(String endereco) throws IOException {
            int separador = endereco.lastIndexOf(':');
            if (separador <= 0)
                throw new IllegalArgumentException("Use IP:PORTA. Recebido: " + endereco);

            String host = endereco.substring(0, separador);
            int porta = Integer.parseInt(endereco.substring(separador + 1));
            if (porta < 1 || porta > 65535)
                throw new IllegalArgumentException("Porta invalida: " + porta);

            this.endereco = endereco;
            conexao = new Socket();
            try {
                conexao.connect(new InetSocketAddress(host, porta), 5000);
                conexao.setSoTimeout(120000);
                saida = new ObjectOutputStream(conexao.getOutputStream());
                saida.flush();
                entrada = new ObjectInputStream(conexao.getInputStream());
            } catch (IOException erro) {
                conexao.close();
                throw erro;
            }
        }

        public void enviar(Comunicacao mensagem) throws IOException {
            saida.writeObject(mensagem);
            saida.flush();
            saida.reset();
        }

        public Comunicacao receber() throws IOException, ClassNotFoundException {
            Object recebido = entrada.readObject();
            if (recebido instanceof ErroOperacao)
                throw new IOException("Servidor " + endereco + ": "
                    + ((ErroOperacao) recebido).getMensagem());
            if (!(recebido instanceof Comunicacao))
                throw new IOException("Mensagem invalida de " + endereco);
            return (Comunicacao) recebido;
        }

        @Override
        public void close() {
            try {
                enviar(new EncerrarUso());
            } catch (IOException erro) {
                // Conexao pode ter sido encerrada pelo servidor.
            }
            try {
                conexao.close();
            } catch (IOException erro) {
                System.out.println("[CLIENTE] Falha ao fechar " + endereco);
            }
        }
    }
}
