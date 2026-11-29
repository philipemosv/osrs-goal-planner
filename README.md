# Burnout-Free Planner (plugin RuneLite)

Agenda semanal anti-burnout, objetivos com progresso automático, streak, vales de pulo e recompensas.
Somente leitura e sugestão: o plugin não envia input, menus nem chat para o jogo.

## Rodar em modo dev

Requisito: JDK 11+ (testado com JDK 17; RuneLite 1.13.8).

```bash
# se `java` não estiver no PATH, aponte para um JDK, ex.:
export JAVA_HOME=/caminho/para/jdk-17

./gradlew test   # testes JUnit do domínio
./gradlew run    # abre o RuneLite (--developer-mode) com o plugin carregado
```

Conta Jagex: o cliente de dev precisa do fluxo descrito em
https://github.com/runelite/runelite/wiki/Using-Jagex-Accounts.

No cliente: ícone de alvo na barra lateral → painel. Configurações em *Burnout-Free Planner* (lista de plugins).

## Estrutura

- `domain/` — Java puro, sem RuneLite: agenda, regras (concluir/pular/trocar, streak, vales,
  reorganização da semana), anti-burnout, objetivos, conquistas, parsing de chat. Coberto por testes.
- `GoalPlannerPlugin` — eventos do jogo → domínio; painel, infobox, notificações.
- `PlannerStore` — persistência JSON via `ConfigManager` por RSProfile (estado, banco, KC, waves).

## Regras implementadas

| Regra | Comportamento |
|---|---|
| Pontos | por sessão concluída (REST também): LEARNING 15, MONEY 10, MINIGAME 10, AFK 8, SPEND 5, REST 10; +20 a cada 7 dias de streak; +25 por conquista |
| Streak | conta dias com ao menos uma sessão concluída; pular **com vale** preserva, sem vale zera |
| Vales | +1 por semana (seg–dom) com tudo resolvido e nenhum pulo sem vale; máximo 3 |
| Pular | a sessão vai para o próximo dia da semana com sessão de prioridade menor (nunca ocupa REST, nunca adiciona carga); a sessão deslocada sai |
| Trocar | troca com qualquer sessão pendente mais tarde na mesma semana |
| Pausar / Retomar | o tempo pausado não conta nem dispara o aviso; pausa sozinho no logout e ao fechar o cliente, e só retoma pelo botão |
| Desfazer pulo | restaura streak, vale, pontos e a semana; só o último pulo de hoje, enquanto nenhuma outra ação o invalidar |
| Outra atividade | substitui uma sessão pendente só naquele dia (não aceita REST); não mexe na agenda nem no streak |
| Colosseum | conta tentativas (início de run por mensagem de wave, ou morte na região 7216); aviso/notificação ao atingir o limite (padrão 3) |
| Tempo | infobox fica vermelha e notifica ao passar da duração alvo |
| Skill AFK | ao concluir, registra a skill que mais ganhou XP; sugere trocar após 3 sessões seguidas na mesma |
| REST | mensagem leve no chat ao logar em dia de descanso |
| Conquistas | primeiro kill de boss (KC = 1), Colosseum wave 12, Inferno wave 69, cada 99, streak 7/30. 99s que você já tinha entram sem pontos |

Formato da agenda na config: `TIPO|Atividade|minutos;TIPO|Atividade|minutos`.
Recompensas: `Nome:pontos;Nome:pontos` (desbloqueiam pelo total de pontos; "Resgatar" marca como usada).
