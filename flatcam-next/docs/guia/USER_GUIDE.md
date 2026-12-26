# Guia de uso do FlatCAM FX — 2026-10-28

Abra **Ajuda > Guia de uso** ou pressione **F1**. O guia abre uma única aba
fechável ao lado do Plot Area, preservando o artigo e a busca ao voltar à aba.
Reabrir depois de fechá-la começa pelo fluxo principal. A leitura não altera
objetos, parâmetros ou arquivos do projeto.

O conteúdo funciona sem internet, em Português (Brasil) ou English, conforme
o idioma escolhido para a interface. Não usa navegador ou WebView. Não
substitui os tooltips dos campos nem a lista de atalhos existente.

## Conteúdo inicial

| Assunto | Conteúdo |
| --- | --- |
| Fluxo principal | Importar, preparar/panelizar, gerar Geometry, gerar CNC Job e exportar |
| Abrir e navegar | Tipos de objetos, unidades, seleção, propriedades, zoom, pan e snap |
| Outline / Edge_Cuts | Contorno físico, conversão em área, recortes internos e uso como referência |
| Panelização | Conjunto de camadas, caixa comum, grade, espaçamento e prévia |
| Duas faces | Espelhamento, referência comum e furos de alinhamento |
| Isolation | Diâmetro/perfil, passes, sobreposição e passagem para CNC |
| NCC | Área, margem, ferramentas, Rest, Connect e cobertura |
| Cutout | Formato, placa/painel, pontes e parâmetros de corte |
| Drilling | Ferramentas, alturas, avanços, troca e exclusões |
| Geometry → CNC Job | Parâmetros por ferramenta, preprocessador, revisão e saída |
| Editor G-code | Rascunho, aplicar, salvar cópia, cancelar e limites da prévia |
| Projetos | `.fcnproj`, intercâmbio `.FlatPrj` e distinção das saídas de máquina |
| Diagnóstico | Visibilidade, alinhamento, regiões não usinadas e parâmetros CNC |

Cada artigo contém finalidade, preparação, passos numerados, pontos para
conferir, um detalhe específico e links para assuntos relacionados. Negrito
destaca controles e conceitos. Blocos de observação e seleção usam as cores
do tema. Os artigos explicam procedimentos; não prescrevem valores de corte
para uma máquina/material que não foram informados.

### Repetir uma operação

Após gerar uma saída, a ferramenta permanece aberta com os parâmetros que
você ajustou. Por exemplo: gere um NCC com Seed, confira o Plot, volte à aba
da ferramenta e mude somente o método para Standard. Gere outra versão para
comparar, sem refazer a escolha da fresa, margem, sobreposição e demais opções.
As saídas anteriores continuam no projeto. Para encerrar o painel, use
**Fechar** ou abra outra ferramenta. Na panelização, repetir a operação usa
os objetos escolhidos no formulário, não o resultado recém-criado.

### Alterar o diâmetro de uma fresa

Nas tabelas de NCC e Isolation, dê duplo clique na célula de diâmetro ou
selecione a linha e pressione **F2**. **Enter** confirma; **Esc** cancela a edição.
Vírgula e ponto decimal são aceitos, nas unidades do objeto. O cálculo usa o
valor informado, preservando a precisão digitada. Por exemplo, é possível
ajustar 0,200 para 0,198 ou informar outro diâmetro válido.

Perfil, passes, método, sobreposição e parâmetros de usinagem da linha são
mantidos. A alteração vale para esta operação e não modifica a Tools Database.
Pressione **Gerar** para criar uma nova saída. Valores inválidos ou duplicados
precisam ser corrigidos ou cancelados antes de gerar; a saída anterior continua
no projeto. Informe o diâmetro efetivo de corte da ferramenta que será usada.

### Janela principal: onde fica cada região

Os artigos gerais do guia (Fluxo principal, Abrir arquivos, Projetos, Outline e
Quando o resultado não parece correto) mostram uma miniatura da janela principal,
montada com os controles reais no tema e no idioma escolhidos. As regiões citadas
nos passos levam os mesmos números do texto. **Mostrar na interface** traz a
região para a frente (seleciona a aba, abre o console se estiver fechado) e faz
ela pulsar na janela de verdade.

![Janela principal com as regiões numeradas como no guia](img/janela-principal.png)

| Nº | Região | Para que serve |
| --- | --- | --- |
| 1 | Menu Arquivo | Abrir Gerber, Excellon e projetos; salvar e exportar |
| 2 | Barra principal | Abrir, salvar, editar, medir, origem e zoom |
| 3 | Aba Projeto | Árvore com os objetos, agrupados por tipo |
| 4 | Plot Area | Desenho dos objetos; zoom, seleção e conferência |
| 5 | Menu Ferramentas | Todas as ferramentas, inclusive panelização e duas faces |
| 6 | Barra de ferramentas CAM | Isolation, NCC, Cutout, Drilling e demais ferramentas |
| 7 | Aba Ferramenta | Onde abre o formulário da ferramenta em uso |
| 8 | Aba Propriedades | Dados do objeto selecionado e geração de CNC Job |
| 9 | Console | Progresso, mensagens e comandos |
| 10 | Barra de status | Mensagens rápidas, coordenadas e unidades |

Os menus **Editar** e **Ajuda** também são marcados nos artigos Outline e
Quando o resultado não parece correto.

### NCC: onde fica cada controle

O artigo **NCC** do guia mostra o próprio painel da ferramenta, desenhado na hora
com o tema e o idioma escolhidos, e numera cada controle citado nos passos. Cada
passo traz o recorte do painel com o controle marcado e o botão **Mostrar na
interface**, que abre o painel NCC na janela e faz o controle pulsar por alguns
segundos. O NCC usa o Gerber selecionado ou, se nenhum estiver selecionado, o
primeiro do projeto. O botão não altera valores, objetos ou arquivos. A figura
usa uma placa de exemplo, não o seu projeto.

![Painel NCC com os controles numerados como no guia](img/ncc-painel.png)

| Nº | Controle | Para que serve |
| --- | --- | --- |
| 1 | Objeto | Gerber ou Geometry cujo cobre é preservado |
| 2 | Seleção | Onde limpar: próprio objeto, área desenhada ou objeto de referência |
| 3 | Selecionar área no desenho | Desenha a área no Plot Area (modo área desenhada) |
| 4 | Tabela de ferramentas | Fresas na ordem de uso; duplo clique ou F2 edita o diâmetro |
| 5–7 | Adicionar, Escolher da base, Remover | Incluem ou retiram fresas |
| 8 | Método | Padrão, Semente, Linhas ou Combinado |
| 9 | Sobreposição (%) | Quanto cada passada cobre da anterior |
| 10–11 | Conectar, Contorno | Ligação entre trajetos e passada final nas bordas |
| 12 | Aplicar parâmetros a todas as ferramentas | Copia os parâmetros da fresa selecionada |
| 13 | Margem | Amplia ou reduz a região limpa; não é profundidade |
| 14–15 | Usinagem do restante e suas opções | As fresas seguintes trabalham só no cobre que sobrou |
| 16 | Prévia dos trajetos | Mostra os trajetos sem criar objetos |
| 17 | Gerar Geometry | Cria a Geometry com uma ferramenta por fresa |
| 18 | Fechar | Fecha o painel |

As imagens desta seção são geradas pelos testes de captura
(`HelpGuideFigureTest`, com `-Dflatcam.tests.snapshots=true`, arquivos `target/guide-overview-<artigo>.png`). Os marcadores dos
passos (`[[id-do-controle]]` no catálogo) são verificados nos 4 idiomas: se um
controle mudar de id, o teste falha.

### Isolation: onde fica cada controle

![Painel Isolation com os controles numerados como no guia](img/isolation-painel.png)

| Nº | Controle | Para que serve |
| --- | --- | --- |
| 1 | Gerber de origem | Objeto cujas trilhas serão isoladas |
| 2 | Tabela de ferramentas | Fresas na ordem de uso; duplo clique ou F2 edita o diâmetro |
| 3–5 | Adicionar, Escolher da base, Remover | Incluem ou retiram fresas |
| 6–7 | Passadas, Sobreposição (%) | Largura da faixa isolada |
| 8 | Aplicar parâmetros a todas as ferramentas | Copia os parâmetros da fresa selecionada |
| 9 | Combinar | Uma Geometry só para todas as fresas |
| 10–12 | Tipo de isolação, Seguir a trilha, Usinagem do restante | Opções avançadas |
| 13–14 | Objeto de exceção, Área retangular | Limitam a isolação a parte da placa |
| 15 | Gerar Geometry | Cria os trajetos |
| 16 | Fechar | Fecha o painel |

### Cutout: onde fica cada controle

![Painel Cutout com os controles numerados como no guia](img/cutout-painel.png)

| Nº | Controle | Para que serve |
| --- | --- | --- |
| 1–2 | Placa única/Painel, Forma convexa | Formato do recorte |
| 3–4 | Diâmetro da ferramenta, Margem | Fresa e afastamento da borda |
| 5–7 | Largura da ponte, Pontes, Tipo de ponte | Quantas pontes, onde e de que tipo |
| 8–10 | Profundidade de corte, Várias passadas, Profundidade por passada | Profundidade total e por passada |
| 11–12 | Pontes manuais, Limpar gaps manuais | Posicionar pontes no Plot Area |
| 13–14 | Gerar (Free-form), Gerar (Rectangular) | Recorte pela forma real ou pelo retângulo |
| 15 | Recortes internos… | Só as aberturas internas, em Geometry separada |

### Drilling: onde fica cada controle

![Painel Drilling com os controles numerados como no guia](img/drilling-painel.png)

| Nº | Controle | Para que serve |
| --- | --- | --- |
| 1 | Excellon de origem | Objeto com os furos |
| 2 | Tabela de ferramentas | Brocas, quantidades de furos e rasgos |
| 3 | Ordem | Sequência das ferramentas |
| 4–6 | Profundidade de corte, Várias passadas, Profundidade por passada | Profundidade dos furos |
| 7–9 | Altura de deslocamento, Avanço Z, Rotação | Movimento entre furos e descida |
| 10–11 | Pausa, Fresar rasgos | Pausa no fundo e furos ovais |
| 12–14 | Troca de ferramenta, Altura inicial, Altura final | Parâmetros comuns |
| 15–16 | Pós-processador, Ordem por proximidade | Controlador e otimização do percurso |
| 17 | Áreas de exclusão | Regiões que a broca deve evitar |
| 18 | Gerar CNC Job | Cria o programa |
| 19 | Restaurar padrões | Volta aos valores padrão da ferramenta |

### Paint: onde fica cada controle

![Painel Paint com os controles numerados como no guia](img/paint-painel.png)

| Nº | Controle | Para que serve |
| --- | --- | --- |
| 1 | Origem | Gerber ou Geometry com as áreas a pintar |
| 2–4 | Diâmetros, Atualizar lista, Tabela de ferramentas | Uma linha por fresa |
| 5–7 | Sobreposição, Margem, Método | Parâmetros da fresa selecionada |
| 8–10 | Conectar caminhos, Contorno, Aplicar a todas | Acabamento e cópia dos valores |
| 11–12 | Ordem, Usinagem do restante | Sequência das fresas e usinagem do restante |
| 13 | Escolher da base | Traz a fresa da Tools Database, com perfil TT e parâmetros CNC |
| 14–18 | Todos, Um polígono, Selecionar, Objeto de referência e sua lista | O que pintar |
| 19 | Prévia dos trajetos | Mostra o percurso sem criar objeto |
| 20 | Pintar | Cria a Geometry _paint |

### Milling: onde fica cada controle

![Painel Milling com os controles numerados como no guia](img/milling-painel.png)

| Nº | Controle | Para que serve |
| --- | --- | --- |
| 1 | Excellon de origem | Objeto com os furos e rasgos |
| 2 | Tabela de ferramentas | Ferramentas a fresar, com quantidade de furos e rasgos |
| 3 | Diâmetro da ferramenta | Fresa, menor ou igual ao menor furo |
| 4 | Escolher da base | Fresa da Tools Database, com parâmetros CNC |
| 5–6 | Gerar para furos, Gerar para rasgos | Cria a Geometry de centro |

### Calibration: onde fica cada controle

![Painel Calibration com os controles numerados como no guia](img/calibration-painel.png)

| Nº | Controle | Para que serve |
| --- | --- | --- |
| 1–3 | Objeto, sua lista, Clique livre | De onde vêm os quatro pontos |
| 4–6 | Obter pontos, Tabela, Cancelar | Marca os pontos e mostra o X e Y alvo |
| 7–11 | Z de deslocamento, Z de verificação, Zerar Z, Z de troca, 2º ponto | Parâmetros do G-code de verificação |
| 12 | Gerar G-code de verificação | Programa que visita os pontos |
| 13–16 | Calcular fatores, Escala X, Inclinação X, Aplicar escala | Fatores a partir dos deltas medidos |
| 17–18 | Objeto a ajustar, Calibrar objeto | Cria a cópia corrigida |

### Rules Check: onde fica cada controle

![Painel Rules Check com os controles numerados como no guia](img/rules-painel.png)

| Nº | Controle | Para que serve |
| --- | --- | --- |
| 1–4 | Cobre topo, Cobre base, Contorno, Excellon 1 | Camadas conferidas |
| 5–8 | Lista de regras, Tamanho da trilha, Distância cobre a cobre, Anel anular | Regras e limites |
| 9 | Executar verificação | Roda as regras marcadas |
| 10–11 | Resultado, Violações | Regras reprovadas e os pontos de cada uma |

### SolderPaste: onde fica cada controle

![Painel SolderPaste com os controles numerados como no guia](img/solderpaste-painel.png)

| Nº | Controle | Para que serve |
| --- | --- | --- |
| 1–3 | Bicos, Diâmetro, Adicionar bico | Bicos disponíveis |
| 4–5 | Gerber da máscara de pasta, Gerar geometria | Primeira etapa: trajetos por pad |
| 6–10 | Z início, Z dispensa, Z parada, Avanço XY, Velocidade frente | Parâmetros da dispensadora |
| 11–12 | Geometria de pasta, Gerar CNC Job | Segunda etapa: o G-code |

### Fiducials: onde fica cada controle

![Painel Fiducials com os controles numerados como no guia](img/fiducials-painel.png)

| Nº | Controle | Para que serve |
| --- | --- | --- |
| 1–2 | Gerber de cobre, Tamanho | Onde e de que tamanho ficam as marcas |
| 3–6 | Automático, Margem, Manual, Segundo fiducial | Posição das marcas |
| 7–9 | Circular, Cruz, Espessura | Forma da marca |
| 10 | Adicionar fiduciais | Cria o Gerber com as marcas |
| 11–12 | Máscara de solda, Adicionar aberturas | Abre a máscara sobre as marcas |

### Copper Thieving: onde fica cada controle

![Painel Copper Thieving com os controles numerados como no guia](img/thieving-painel.png)

| Nº | Controle | Para que serve |
| --- | --- | --- |
| 1–4 | Gerber, Distância, Margem, Área mínima | Origem e afastamentos do preenchimento |
| 5–9 | O próprio objeto, Áreas desenhadas, Desenhar área, Objeto de referência e sua lista | Onde preencher |
| 10–12 | Sólido, Pontos, Adicionar Copper Thieving | Padrão e criação do Gerber _thief |
| 13–15 | Margem, Espessura, Adicionar Robber Bar | Moldura de cobre na borda |
| 16–20 | Máscara de solda, Distância, Ambos, Gerar máscara, Área galvanizada | Máscara para galvanoplastia por padrão |

### Optimal: onde fica cada controle

![Painel Optimal com os controles numerados como no guia](img/optimal-painel.png)

| Nº | Controle | Para que serve |
| --- | --- | --- |
| 1–3 | Gerber a analisar, Precisão, Encontrar | Inicia a busca |
| 4–5 | Distância mínima, Pares | Maior fresa que isola tudo e quantos pontos têm essa distância |
| 6–8 | Locais, Outras distâncias, Locais da distância escolhida | Leva até cada ponto no desenho |

### Calculadoras: onde fica cada controle

![Painel Calculadoras com os controles numerados como no guia](img/calculators-painel.png)

| Nº | Controle | Para que serve |
| --- | --- | --- |
| 1–2 | MM, INCH | Conversão de unidades |
| 3–7 | Diâmetro da ponta, Ângulo da ponta, Profundidade, Calcular, Diâmetro da ferramenta | Largura de corte da fresa em V |
| 8–14 | Comprimento, Largura, Densidade, Crescimento, Calcular, Corrente, Tempo | Galvanoplastia |

### Geometry → CNC Job: onde fica cada controle

![Painel Geometry → CNC Job com os controles numerados como no guia](img/cnc-painel.png)

| Nº | Controle | Para que serve |
| --- | --- | --- |
| 1 | Tabela de ferramentas | Fresas da Geometry; Incluir escolhe as que entram |
| 2–3 | Altura de deslocamento, Profundidade de corte | Alturas de trabalho |
| 4–5 | Várias passadas, Profundidade por passada | Cortes profundos |
| 6–8 | Avanço XY, Avanço Z, Rotação | Velocidades |
| 9 | Compensação da ferramenta | Sobre a linha, por dentro ou por fora |
| 10–11 | Pós-processador, Aplicar a todas | Controlador e cópia dos parâmetros |
| 12–14 | Altura inicial, Altura da troca, Política de deslocamento | Posições e troca de ferramenta |
| 15 | Áreas de exclusão | Regiões a evitar ou sobrevoar |
| 16 | Gerar CNC Job... | Abre a revisão e cria o programa |

### Panelize: onde fica cada controle

![Painel Panelize com os controles numerados como no guia](img/panelize-painel.png)

| Nº | Controle | Para que serve |
| --- | --- | --- |
| 1–3 | Objeto a repetir, Panelizar conjunto, Camadas | O que será repetido |
| 4–5 | Caixa de outro objeto, Contorno de referência | Passo entre cópias pelo tamanho real |
| 6–9 | Colunas, Linhas, Espaçamentos | Grade do painel |
| 10–11 | Limitar o tamanho, Resumo | Cópias que cabem e tamanho final |
| 12–14 | Prévia, Contorno da prévia, Enquadrar prévia | Conferência no Plot Area |
| 15 | Criar painel | Cria os novos objetos |
| 16 | Fechar | Fecha o painel |

### Duas faces: onde fica cada controle

![Painel Duas faces com os controles numerados como no guia](img/sided-painel.png)

| Nº | Controle | Para que serve |
| --- | --- | --- |
| 1–2 | Lista de objetos, Usar seleção da árvore | O que será espelhado |
| 3 | Eixo | Eixo em que a placa vira |
| 4–6 | Centro da placa, Caixa de objeto, Objeto da caixa | Referência da linha de espelhamento |
| 7–8 | Criar cópia espelhada, Prévia | Mantém o original e mostra o resultado |
| 9 | Espelhar | Executa o espelhamento |
| 10–11 | Diâmetro, Marcar furo no Plot | Furos de alinhamento |
| 12 | Criar furos de alinhamento | Cria o Excellon dos pinos |
| 13 | Fechar | Fecha o painel |

### Outline

O artigo distingue três representações: linhas do perímetro, área preenchida
da placa e trajeto compensado da fresa. O comando atual é **Editar > Converter
> Contorno → Área**, que cria uma Geometry `_area` a partir de um Gerber ou
Geometry com contornos fechados. A orientação descreve a conservação de
regiões separadas/recortes e a recusa de segmentos abertos, sem prometer reparo
automático do desenho.

A caixa de referência da panelização determina o passo; o contorno da prévia
determina o desenho mostrado. A área pode servir de referência ao NCC, e o
Cutout gera o trajeto de recorte. A utilidade Caixa delimitadora é diferente
da reconstrução do formato real.

## Navegação e layout

**Ctrl+F** leva à busca. A busca cobre título e conteúdo, ignora acentos e
exige todas as palavras. Sem correspondência, mostra uma orientação para
reformular a consulta. Limpar restaura o índice; um link relacionado limpa
a busca antes de abrir o artigo de destino.

O índice usa ícones das ferramentas, incluindo as variantes escuras. Em
larguras menores que 650 pixels lógicos, a lista passa para cima do artigo;
as duas áreas mantêm rolagem própria. Texto quebra linhas na largura
disponível. Os atalhos gerais que alteram o Plot não são disparados pela
navegação do guia.

`help-guide.css` é carregado nos quatro temas por `ThemeOption`. Isso é
necessário porque os temas clássicos não carregam `components.css`. A versão
inicial sem essa folha compartilhada deixava os `Text` do corpo pretos nos
temas clássicos; a regressão confere a cor efetiva após renderizar.

## Manutenção e verificação

`HelpGuideCatalog` registra IDs estáveis, categorias, ícones e relações.
As sete partes de cada artigo ficam nos catálogos `guide.topic.<id>.*` em
`tools/ui_text_catalog.json` e `tools/ui_text_en.json`. Edite as duas versões
e gere os recursos com `python tools/write_ui_catalogs.py --strict`.
Somente `**negrito**` é interpretado; o conteúdo não executa HTML/scripts.

`HelpGuideCatalogTest` verifica traduções, ícones, passos e navegação entre
todos os artigos. `HelpGuidePaneTest` confere busca, estado vazio, links,
reutilização/fechamento da aba, F1 declarado no menu, layout estreito e cores
nos quatro temas. `I18nUiTest` confere os dois idiomas em processos isolados
com preferências em memória, inclusive ausência de efeito do atalho G no
Plot quando o guia está selecionado. A auditoria inclui os controles e links
de todos os artigos.

Capturas reproduzíveis de Panelização, NCC e Outline em
`flatcam-fx/target/i18n-review/<idioma>-<tema>-guide-<assunto>.png`; a variação
estreita termina em `guide-narrow.png`. Elas usam uma janela JavaFX invisível, fora da tela, com pulsos entre as
trocas de artigo. Snapshots sem janela conservavam a imagem antiga do
viewport; essa versão não serviu como evidência da troca visual. As capturas
finais não certificam todos os monitores/DPI físicos. O menu/atalho foi testado
na cena; a rodada não automatizou a tecla física do sistema operacional.

Verificação integral: **2137 aprovações, 18 skips opcionais, zero falhas/erros**
(2155 registros), em `target/guide-verify.log`/JSON. A revisão adicional da
janela invisível passou em `target/guide-window-review.log`. Probe do launcher
existente aprovado em `target/guide-native-probe.log`; não há novas
dependências ou alterações no executável nativo. Resultado consolidado em
[CONTEXTO_E_PROGRESSO.md](../estado/CONTEXTO_E_PROGRESSO.md).

Ainda não é um manual completo das 24 ferramentas: tópicos dedicados de
Paint, Milling, calibração, checagem de regras e demais utilitários podem ser
adicionados ao mesmo índice. Links do guia consultam artigos; não iniciam
operações de usinagem.
