# VelnaCache

[![CI](https://github.com/arthurdanielp/velnacache/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/arthurdanielp/velnacache/actions/workflows/ci.yml)
[![Java 17+](https://img.shields.io/badge/Java-17%2B-165A85)](https://openjdk.org/projects/jdk/17/)
[![Maven](https://img.shields.io/badge/Maven-3.9.11-87405B)](.mvn/wrapper/maven-wrapper.properties)
[![MIT](https://img.shields.io/badge/License-MIT-32735B)](LICENSE)

[English](README.md) · **Português brasileiro**

VelnaCache guarda resultados reutilizáveis na memória da JVM. Evite repetir consultas ou cálculos, limite o número de entradas e defina por quanto tempo cada valor pode ser usado. A biblioteca é segura para acesso concorrente e não tem dependências de execução.

## VelnaCache Server

Para acessar o cache via HTTP a partir de Java ou outras linguagens, use o [VelnaCache Server](https://github.com/arthurdanielp/velnacache-server). Ele usa esta biblioteca para armazenar JSON em memória e inclui imagem Docker e Swagger UI.

## Instalação local

Use um JDK 17 ou superior e configure `JAVA_HOME`. O Maven Wrapper baixa o Maven na primeira execução. No PowerShell, substitua `./mvnw` por `.\mvnw.cmd`. Com Maven instalado, use `mvn install` na raiz do projeto. A versão 0.1.0 ainda não foi publicada no Maven Central.

```sh
git clone https://github.com/arthurdanielp/velnacache.git
cd velnacache
./mvnw clean install
```

Adicione ao bloco `dependencies` do projeto consumidor.

```xml
<dependency>
  <groupId>io.github.arthurdanielp</groupId>
  <artifactId>velnacache</artifactId>
  <version>0.1.0</version>
</dependency>
```

## Início rápido

Por padrão, o cache usa LRU, aceita até 1.024 entradas e não define prazo de expiração.

```java
var cache = CacheBuilder.<String, String>newBuilder().build();
cache.put("user:1", "Arthur");
String name = cache.get("user:1");
cache.remove("user:1");
```

O [exemplo completo](examples/Example.java) usa um TTL menor para um usuário e carrega outro sob demanda.

```java
import io.github.arthurdanielp.velnacache.*;
import java.time.Duration;
import java.util.Map;

public class Example {
    public static void main(String[] args) {
        var directory = Map.of("user:1", "Arthur", "user:2", "Ana");
        Cache<String, String> names = CacheBuilder.<String, String>newBuilder()
                .maximumSize(1000)
                .expireAfterWrite(Duration.ofMinutes(5))
                .evictionPolicy(EvictionPolicy.LRU)
                .build();

        names.put("user:1", "Arthur", Duration.ofSeconds(30));
        System.out.println(names.get("user:1"));
        System.out.println(names.getOrCompute("user:2", directory::get));
        names.remove("user:1");
        System.out.println(names.stats());
    }
}
```

```sh
java -cp target/velnacache-0.1.0.jar examples/Example.java
```

## Como o cache escolhe o que remover

Ao inserir uma chave nova com o cache cheio, as entradas vencidas saem primeiro. Se ainda faltar espaço, a política escolhe uma vítima.

| Política | Entrada removida | Efeito de atualizar uma chave |
| --- | --- | --- |
| FIFO | Inserida há mais tempo | Mantém a posição original |
| LRU | Lida ou escrita há mais tempo | Torna-se a mais recente |
| LFU | Menos acessada, com desempate pela menos recente | Soma um acesso |

Na LFU, a inserção conta como um acesso. Os contadores não sofrem redução periódica. FIFO e LRU usam mapa ordenado com custo médio constante sem TTL. LFU mantém grupos de frequência em árvore. Alterar um grupo ou prazo custa O(log n).

## Expiração e estatísticas

- `expireAfterWrite` inicia o prazo a cada gravação. `put(k, v, ttl)` substitui o prazo apenas nessa gravação. Uma nova gravação comum volta ao padrão. Leituras não renovam o TTL.
- O relógio é monotônico. A entrada vence no instante do prazo. A próxima operação remove todas as vencidas, inclusive em `size()` e `stats()`. Um cache ocioso pode reter referências vencidas. Não há thread para encerrar.
- `get` e `remove` retornam `null` quando a chave está ausente. Argumentos ou resultados de cálculo nulos geram `NullPointerException`. Capacidades e durações devem ser positivas e o TTL deve caber em um `long` de nanossegundos, sob pena de `IllegalArgumentException`.
- `stats()` captura acertos, faltas, remoções por capacidade, expirações e tamanho. `hitRate()` retorna a fração de acertos ou zero antes da primeira consulta. `clear()` preserva os contadores. Remoções explícitas não contam como substituições.

## Concorrência e limites

Compartilhe o cache após a construção. Um bloqueio por instância protege dados, índices e contadores. Operações concorrentes podem esperar, sobretudo quando muitas entradas vencem juntas. O limite é por quantidade de chaves, sem controle de bytes. Valores são referências compartilhadas. Mantenha `hashCode` e `equals` das chaves estáveis.

`getOrCompute` contabiliza apenas a consulta inicial. Em caso de falta, calcula fora do bloqueio e verifica a chave novamente. Uma entrada válida existente vence. Cálculos simultâneos podem se repetir e um cálculo em andamento pode repovoar o cache após `remove` ou `clear`. Use funções que tolerem repetições. Exceções são propagadas sem armazenar o resultado.

## Testes e benchmarks

```sh
./mvnw test
./mvnw clean install
./mvnw -f benchmarks/pom.xml clean package
java -jar benchmarks/target/benchmarks.jar -wi 1 -i 1 -w 100ms -r 100ms -f 1 -foe true
java -jar benchmarks/target/benchmarks.jar -rf json -rff target/jmh.json
```

O primeiro comando Java faz uma validação curta. Use o último para medir com dois processos JVM por cenário. O JMH testa as três políticas com 1.024 e 65.536 entradas. Mede inserção com substituição, leituras com acerto, lotes de 512 remoções e quatro threads compartilhando um cache com uma escrita em média a cada quatro consultas. A remoção usa nanossegundos por operação. Os outros cenários usam operações por segundo. Registre hardware, sistema e JVM ao compartilhar resultados.

O Maven gera os JARs binário, de fontes e de JavaDoc em `target/`. Os testes usam relógio controlado e um modelo de referência com sementes fixas.

## Planos e contribuição

Planejamos avaliar o custo de expirações simultâneas e medir a contenção com mais threads. Para contribuir, consulte o [guia](CONTRIBUTING.md), o [código de conduta](CODE_OF_CONDUCT.md) e a [política de segurança](SECURITY.md).

[Histórico](CHANGELOG.md) · [Licença MIT](LICENSE)
