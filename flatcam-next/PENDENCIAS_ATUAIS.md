# Pendências atuais do FlatCAM FX

Atualizado em **20/12/2026**. Base: `aa68ff32` (Beta 11) e as mudanças de
20/12 descritas abaixo.

Este é o mapa vigente. Ele mantém os **42 pacotes de trabalho** e os IDs do
[mapa de 18/11/2026](docs/estado/PENDENCIAS_ATUAIS_20261118.md), que continua
como referência dos critérios de conclusão detalhados e das ressalvas de cada
item. Pacote de trabalho não é bug nem funcionalidade ausente: o tipo (Otimizar,
Validar, Decidir, Experimento...) diz o que falta. Não há porcentagem global de
paridade.

## O que mudou desde 18/11

| Entrega | Itens afetados |
|---|---|
| **Beta 9** (21/11): restauração e redimensionamento da janela entre monitores com escalas diferentes; ícone FX | REL-01 concluído. VAL-02 continua: a conferência manual ampliada não foi feita |
| **Beta 10** (27/11): unidades consistentes ao importar Gerber/Excellon em projeto existente, CNC Job desenhado na escala do Plot, Rules Check e 2-Sided na unidade do Plot, escala do Gerber atualiza aberturas; Tcl `open_gerber`/`open_excellon`/`scale` seguem a mesma regra | Correção fora do mapa. Ampliou o escopo de VAL-03 (conferir unidades mistas nos fluxos) |
| **Beta 10:** Paint com **Usar somente fresas selecionadas** | Relacionado a CAM-02, mas não o resolve: o transporte do perfil TT e dos parâmetros CNC da DB continua pendente |
| **Beta 11** (27/11): Geometry → CNC Job por grupos de fresas; filtro por fresa e seleção em lote nos editores Geometry e Excellon | PAR-05 avançou (lote e filtro). A conferência gesto a gesto contra o Python continua |
| **Beta 11:** Solder Paste usa os bicos marcados; o CNC Job usa os trajetos gravados na Geometry | CAM-06 avançou na seleção de fontes. Classificação e reabertura continuam |
| **20/12:** recorte por linha no Lines e seleção do segmento mínimo no buffer, com saída idêntica | PERF-02 concluído; PERF-01 parcial. Ver [PERF_REST_LINES_20261220.md](docs/cam/PERF_REST_LINES_20261220.md) |
| **20/12:** regressão completa da revisão atual | REL-02: ver o resultado na tabela |
| **20/12:** documentação movida para [docs/](docs/README.md) por assunto | Somente organização; links e scripts atualizados |

## Sequência recomendada

1. **REL-02 e VAL-03:** conferir o pacote da candidata à Beta 12 (instalação,
   upgrade, smoke do artefato) e percorrer os fluxos com unidades mistas,
   novidade da Beta 10.
2. **PERF-01 (restante):** atacar os buffers `core`/`needed` da máscara Rest,
   que seguem dominando o tempo, mantendo a saída idêntica.
3. **CAM-02/03 e PAR-01/03/04:** Paint com TT/DB, opções da Tools Database,
   comandos Tcl e preferências.
4. **UX-02/03/04:** ajuda e conferência visual e linguística.
5. **FUT/RND experimentais**, sem migração antecipada.

**VAL-01 corre em paralelo:** continua aguardando os dados do testador.

## Estado por pacote

Legenda: **Concluído** · **Em andamento** (houve entrega parcial desde 18/11) ·
**Aberto** (sem mudança desde 18/11) · **Aguarda** (depende de terceiros).

### Desempenho CAM

| ID | Pacote | Estado | Observação |
|---|---|---|---|
| PERF-01 · P1 | Buffers e listas da máscara Rest | Em andamento | Cópias de lista removidas: −9% na Audio, −3% na Breadboard. Os buffers da máscara continuam |
| PERF-02 · P1 | Recortes repetidos das linhas em Lines | Concluído | −25% a −29% nas Horizon, caminhos idênticos |
| PERF-03 · P2 | Memória, cancelamento e workers em cargas grandes | Aberto | |
| PERF-04 · P2 | Pontos e custo da Espiral densa | Aberto | |
| PERF-05 · P3 | Índice dos extremos do Connect | Aberto | |

### Relatos e validação

| ID | Pacote | Estado | Observação |
|---|---|---|---|
| VAL-01 · P1 | Relato Rest com várias Clear | Aguarda | Dados do testador |
| VAL-02 · P1 | Matriz ampliada de múltiplas telas e DPI | Aberto | A correção saiu na Beta 9; falta a conferência manual |
| VAL-03 · P1 | Fluxos visuais completos com arquivos variados | Aberto | Incluir unidades mistas (Beta 10) e grupos CNC (Beta 11) |

### CAM e CNC

| ID | Pacote | Estado | Observação |
|---|---|---|---|
| CAM-01 · P1 | Cobertura real dos caminhos por fresa | Aberto | O corpus comunitário foi baixado de novo em 20/12 e está disponível localmente |
| CAM-02 · P2 | Perfil TT e parâmetros CNC da DB no Paint | Aberto | A seleção de fresas da Beta 10 não transporta TT/DB |
| CAM-03 · P2 | Opções avançadas da Tools Database | Aberto | |
| CAM-04 · P2 | Parâmetros restantes dos preprocessadores | Aberto | |
| CAM-05 · P2 | Alvos de cobertura após transformar/panelizar | Aberto | |
| CAM-06 · P2 | Classificação e reabertura do SolderPaste | Em andamento | Seleção de bicos e trajetos gravados (Beta 11) |
| CAM-07 · P2 | Ordem dos trajetos e levantamentos | Aberto | |

### Paridade funcional

| ID | Pacote | Estado | Observação |
|---|---|---|---|
| PAR-01 · P2 | Famílias de comandos FlatCAM no Tcl | Aberto | Unidades de `open_*`/`scale` ajustadas na Beta 10; nenhuma família nova |
| PAR-02 · P2 | Dialeto Tcl mais completo | Aberto | |
| PAR-03 · P2 | Preferências de mouse e cursor | Aberto | |
| PAR-04 · P2 | Preferências restantes campo a campo | Aberto | |
| PAR-05 · P2 | Gestos, atalhos e opções avançadas dos editores | Em andamento | Filtro por fresa e seleção em lote em Geometry/Excellon (Beta 11) |
| PAR-06 · P2 | Demais idiomas do Python | Aberto | |
| PAR-07 · P2 | Subconjuntos não importados de SVG/DXF | Aberto | |

### Projetos e dados

| ID | Pacote | Estado | Observação |
|---|---|---|---|
| IO-01 · P2 | Opções avançadas e macros no FlatPrj | Aberto | |
| IO-02 · P2 | Recusas do exportador legado | Aberto | |
| IO-03 · P2 | Scripts/documentos como objetos do projeto | Aberto | |
| IO-04 · P3 | Limite de 10 MB da Tools Database | Aberto | |

### Interface e ajuda

| ID | Pacote | Estado | Observação |
|---|---|---|---|
| UX-01 · P1 | Clareza da seleção de ferramentas no Rest | Aberto | |
| UX-02 · P2 | Guia das ferramentas secundárias | Aberto | O guia ainda não descreve grupos CNC nem a seleção de bicos |
| UX-03 · P2 | Traduções e mensagens dinâmicas | Aberto | A Beta 11 adicionou 20 mensagens em cada idioma, sem revisão nativa |
| UX-04 · P2 | Layouts, tabelas, tooltips e diálogos | Em andamento | Auditoria de capturas em 20/12: 7 defeitos P1, 11 ajustes P2 e uma decisão de idioma. Ver [AUDITORIA_VISUAL_20261220.md](docs/interface/AUDITORIA_VISUAL_20261220.md) |

### Plot e renderização

| ID | Pacote | Estado | Observação |
|---|---|---|---|
| RND-01 · P3 | Backend gráfico com buffers persistentes | Aberto | |
| RND-02 · P2 | Latência fria e fluidez em GPUs/DPI | Aberto | |
| RND-03 · P2 | Cache/raster e camadas densas | Aberto | |

### Distribuição e validação

| ID | Pacote | Estado | Observação |
|---|---|---|---|
| REL-01 · P1 | Beta com a correção multitela | Concluído | Beta 9 (MSI 0.1.90) |
| REL-02 · P1 | Regressão integral e pacote da candidata | Em andamento | Suíte completa aprovada em 20/12 (`mvnw clean verify`, limpeza ativa): 2.727 testes, 0 falhas, 22 opcionais ignorados. Faltam instalação/upgrade, round-trips do corpus e smoke do artefato da Beta 12 |
| REL-03 · P1 | Controladores e usinagem física | Aguarda | Equipamento e operador |
| REL-04 · P3 | Assinatura digital e atualização automática | Aberto | |

### Evoluções futuras

| ID | Pacote | Estado | Observação |
|---|---|---|---|
| FUT-01 · P3 | GEOS nativo via FFM / Rust | Em andamento | Protótipo na máscara Rest: −5%/+5% de CPU, −25%/−37% de alocação, saída não idêntica na Audio. Não integrar; ver [GEOS_FFM_PROTOTYPE_20261220.md](docs/cam/GEOS_FFM_PROTOTYPE_20261220.md) |
| FUT-02 · P2 | Climb/Conventional por fresa NCC/Paint | Aberto | |
| FUT-03 · P3 | Exclusões CAM vinculadas ao objeto | Aberto | |
| FUT-04 · P3 | Importação direta de KiCad/Eagle/EasyEDA | Aberto | |
| FUT-05 · P3 | Novo esquema de projetos Evo | Aberto | |

**Totais:** 2 concluídos, 6 em andamento, 2 aguardando terceiros, 32 abertos.

## Limites desta atualização

O estado foi derivado dos commits, das notas das Betas 9 a 11 e do trabalho de
20/12. Itens marcados como "Aberto" não foram reinspecionados no código. As
contagens do inventário de 18/11 (comandos Tcl, `ToolDefaults`, tópicos do
guia) não foram recalculadas.
