# Plano do jogo de descanso de tela (Espada + Patos)

Guardado aqui pra não se perder se a conversa acabar. Ordem combinada: 1) ajustes do balão e da espada (feitos), 2) modelos dos patos, 3) o jogo, 4) TV de vídeo com lista de reprodução.

## Já feito
- Espada solta depois de 2 min sem tocar na tela (o painel recebe ACTION_OUTSIDE e avisa o serviço).
- Pato aparece, a espada persegue (devagar, erra 3 em 10) e golpeia com o leque verde do gif + raios azuis.
- Balão azul com letra preta e contorno branco, fonte sem serifa, tamanho ajustável em ▦ (verse_size). Versículo fica 12 a 45 s na tela.
- Alucard aparece de vez em quando; a espada voa em volta dele.

## Regras do jogo (pedidas pelo Gilberto)
- Liga/desliga o jogo por uma opção no painel.
- Espada: começa com 50 corações e 3 vidas. Perdeu as 3 vidas = game over, volta tudo do nível 1.
- Nível: sobe com kills. Ao subir, ganha 5 pontos que ELA escolhe: +5 corações, +5 de dano ou +1 vida.
- Nível 1-49 modelo A. Nível 50+ modelo B (duas lâminas laterais saindo do cabo). Nível 60: rastro de luz azulada e dano ao se mover. Nível 70+: mais agressiva. Máximo 99.
- Patos têm vida e tamanho (mais vida = maior). Vida base 70/85, crescendo com o nível da espada.
  - Azul: mais rápido. Verde: mais vida e revive uma vez (a espada ganha essa vida ao matar). Vermelho: mais corações.
- A cada 100 kills aparece o BOSS: patão com olho vermelho que ataca a espada; força baseada no nível dela.
- Vencer o boss mostra o botão Renascer: recomeça com buffs aleatórios.
- Contadores no painel: kills da partida e kills totais.
- Medalha por versículo (de Gênesis a Apocalipse). Todos desbloqueados = botão Renascer. Medalha de ouro e RGB para os patos pet.

## Patos raros
- Pato RGB (0,001% por pato novo): ao matar, vira pet atrás da espada; a cada pato morto depois disso a espada fica mais rápida. Reset do bônus de velocidade no game over e no Renascer; o pet fica.
- Pato de Ouro (0,00001%): pet que dispara laser perfurante pelos olhos, dano 1 que acelera quanto mais tempo travado no alvo. O pet fica; o multiplicador reseta no game over e no Renascer.
- Com poder: Cyborg (laser vermelho, 1-3%), Kamikaze (explode em 10 s, tira 15 corações), Bruxo (inverte o quique), Tempestade (redemoinho), Ilusionista (3 clones), Cobrador (rouba 1 de dano, devolve em dobro).
- Bíblicos (16): Turbante, Areia, Cacto, Capa de Chuva, Mergulhador, Baleia, Coroa, Armadura, Golias, Harpa, Juba de Leão, Pergaminho, Pastor, Cesta de Pães, Vinha, Trombeta.
- Buffs/debuffs do Renascer: Olho de Águia (mais dano em patos raros), Magnetismo de Encrenca (patos raros aparecem mais), sorte para achar pets etc.

## Ideias de arquivos
- Familiar.java (cena), futuras: Game.java (regras e salvamento), DuckKinds.java (tipos de pato), Medals.java (versículos desbloqueados em bits).
- Sprites: familiar_sword.png (gif novo), alucard_idle.png, duck_target.png. Modelos de pixel art da espada (A e B) vieram do 3924.png (folha SotN).

## Depois do jogo
- TV Philco flutuando com vídeo de uma pasta (lista de reprodução), redimensionável pelas quinas; olho de peixe se der.


## Atualização (arquivos novos do Gilberto)
Tudo que ele mandou está em `referencias/` (gifs, folhas de sprites, os 2 modelos de espada, o gif e o som do Puxa-Frango). Sons já estão em `res/raw/`: `level_up.mp3` (2 s, som de subir de nível da espada) e `puxa_frango.mp3` (8 s).

### Decisões novas
- O ataque da espada NÃO é raio. É a estocada do jogo: gira no lugar acelerando (WIND-UP), recua um pouco e dispara em linha reta com o rastro verde da folha `sprite ataque espada.png` (4 tons, do escuro ao brilhante, um por faixa de nível). Sem brilho azul em volta da espada.
- Modelos de espada em pixel art: `modelo 1` (nível 1 a 49) e `modelo 2` (nível 50+, com as duas lâminas laterais). Já em `familiar_sword.png` (quadro 0 e quadro 1). Só o 1 está em uso.
- Alucard: raro. Hoje só aparece depois de ~5 min da espada solta, e a cada 4 a 8 min. Quando o jogo existir: vira BOSS depois de 1000 kills com 5% de chance (ele tem muitas animações, ver `sprite do movimento.png` e `castlevaniasotnsheet1.gif`).
- Puxa-Frango: outro boss aleatório, 2,5% de chance, tem gif (500x500, 16 quadros) e som próprio.
- Painel de medalhas: um botão no painel abre um SEGUNDO painel com as medalhas, em prateleiras de madeira com casas (a imagem de exemplo do Gilberto tem 4 casas empilhadas).
- Versículo: balão azul, letra preta com contorno branco, tamanho ajustável (verse_size). Está bom de ler.

### Lógica do Sword Familiar (PDF "logica_sword_familiar_sotn") - resumo
- Variáveis: LVL 1-99, EXP 0-99 (100 = sobe de nível), STATE, TIMER, ANGULAR_VEL, CHARGE_TIMER, TARGET_VECTOR.
- Estados (60 FPS): 0 IDLE (órbita com inércia), 1 SCAN (alvo hostil mais próximo, HP>0, na tela), 2 WIND-UP (trava o alvo, calcula theta = atan2(dy,dx), gira no lugar enquanto TIMER cai), 3 STRIKE (velocidade linear na direção theta + hitbox), 4 RECOVERY (desliga a hitbox, freia e volta ao 0).
- Ataques no STRIKE: investida simples; giro contínuo (360 graus, vários ticks de dano); combo de estocadas (nível 80+, 2 a 4 investidas seguidas sem voltar ao 0).
- Giro de impulso: zera VX e VY, CHARGE_TIMER = 30-40 quadros (nível baixo) até 0-3 (nível 80+), ANGULAR_VEL cresce; nos últimos quadros faz micro-recuo (-cos, -sin); no disparo Vx = SPEED_MAX*cos(theta), Vy = SPEED_MAX*sin(theta). Estocada trava o ângulo com a ponta no alvo; corte giratório mantém o giro no máximo.
- Escala por nível (1-49 / 50-79 / 80-99): SCAN 45 / 15 / 1-3 quadros; WIND-UP 30-40 / 10 / 0-3; projétil 4 / 8 / 12+ px por quadro; padrão: golpe único e retorno lento / perseguição contínua / combos sem recuo; visual: lâmina cinza / brilho azul claro / aura azul intensa com rastro.
- XP: EXP_Ganha = floor(log2((2 * EXP_Base_Inimigo) / LVL)), mínimo 1. 100 pontos por nível (9.800 do 1 ao 99).
- Dano: só CUT. RAW_ATK = LVL + bônus do golpe (+ Mojo Mail). Dano_Final = (RAW_ATK - DEF/2) * ((256 - DEF)/256). IMMUNE/ABSORB = 0 ou 1; WEAK x2; RESIST /2. I-frames de ~15 quadros no alvo (exceto multihit).
- Nível 50: vira equipamento (ATK = nível do familiar); exclusão mútua com a espada na mão.
- Magia Sword Brothers (MP >= 30, gasta 30): 6 lâminas espectrais em órbita expandida, vários golpes CUT escalados pelo LVL.

### Pendente
- TV Philco de vídeo (pasta como lista de reprodução, redimensionar pelas quinas, olho de peixe com plano B). A moldura sai de `7_Sem_Título_20261106171530.png`.
- Respostas ainda não dadas: chance dos patos raros (RGB e ouro) e como sortear as medalhas de versículo.
- Rodada N = N patos na tela (ideia: ondas, tipos misturados, no máximo ~12 ao mesmo tempo).


## Atualização 3
### Feito nesta versão
- TV Philco de vídeo: moldura com vidro vazado, playlist por pasta (pastas salvas em ▦ > "TV de vídeo"), controles (tocar/pausar, anterior, próximo, embaralhar, barra de progresso), lista de vídeos e de pastas dentro da própria TV, mover arrastando e redimensionar pelas 4 quinas. Arquivos: TvService, TvView, TvLibrary. FALTA: olho de peixe (precisa de OpenGL; deixado de fora pra não arriscar a TV não abrir).
- Painel: nomes embaixo dos botões, texto e botões maiores, fundo barroco (parchment.jpg), céu do dia = gif do sol nascendo. Bug corrigido: a cor dos nomes sumia depois de um tempo (deslocamento do shader sem módulo).
- Espada solta: aparece em qualquer lugar da tela; rastro alinhado; ricochete nas bordas; erra de forma aleatória (40% de erro de propósito, e o pato também pode sair da frente).
- Versículos: o 1º sai no primeiro pato morto; os seguintes só depois de 5, 7, 10 e 10 min (10 min é o máximo). Tocar na tela acaba com a espada solta e tudo recomeça do zero.
- Batalha da noite (19h às 6h): 10% das vezes em que um pato ia aparecer, a espada azul de raio entra e luta com a espada dos patos (4 rodadas: giram, disparam uma na outra, choque, recuo). Intervalo mínimo de 2 min entre batalhas.

### Segundo ataque da espada: ATAQUE DE PROFUNDIDADE (só nível 70+) - PDF Logica_Ataque_Profundidade_Espada
- Ilusão 2.5D: escala, camada (z-index), brilho e hitbox mudam juntos. Sem sprites novos, só scale/alpha da mesma imagem.
- Variáveis: estado (SEGUINDO, RECUANDO_FUNDO, MERGULHANDO, IMPACTO), profundidadeZ (0 = perto, 1 = longe, 20% do tamanho), alvoX/alvoY, recuoX/recuoY, hitboxAtiva, timerImpacto.
- SEGUINDO: acha o alvo, salva alvoX/alvoY, define o ponto de recuo (alvoX +- 80, alvoY - 70), hitbox desligada.
- RECUANDO_FUNDO: profundidadeZ += 2.5*dt; vai pro ponto de recuo com lerp (5*dt); escala = 1 - Z*0.8; brilho = 1 - Z*0.55; com Z > 0.3 vai pra trás do cenário (z -1); aponta pro alvo; em Z >= 1 atualiza o alvo e vai pra MERGULHANDO.
- MERGULHANDO: Z -= 7.5*dt (3x mais rápido); lerp até o alvo (14*dt); com Z < 0.3 volta pra frente (z +10); em Z <= 0 vai pra IMPACTO.
- IMPACTO: escala 1.15 e volta a 1.0 (lerp 20*dt), hitbox ligada por 0.08 s, 2 ou 3 cópias translúcidas (50% e 25%) como pós-imagem (pool fixo de 3 posições). Acabou: se o alvo vive, volta ao RECUANDO_FUNDO sem pausa; se não, SEGUINDO.
- Evolui com o nível mexendo só nos multiplicadores (2.5 recuo, 7.5 mergulho).

### Ideia do Sol de Fogo (sun-14.gif, já em assets como fire_sun.png)
- Pato Solar (raro): invoca o Sol de Fogo, que cai devagar e persegue a espada. A espada precisa desviar ou cortar o sol ao meio (corte certo = o pato perde vida e solta brasas). Se o sol encostar, tira corações. Chefe de fogo mais forte: o Sol cresce com o tempo.

### OCR Auto Clicker (app do Gilberto, fonte em referencias/OcrAutoClicker.zip)
- 3 modos: Alvo único, Multi alvos e OCR (lê texto da tela com ML Kit e clica). Kotlin, minSdk 29, ML Kit text-recognition 16.0.1 (modelo embutido, ~50 MB), captura de tela com MediaProjection, serviço de acessibilidade próprio.
- Pedido: virar o 3º painel do Bob, sem a interface do app (MainActivity, PageActivity, Ui), com as 3 opções como botões no painel. Fazer só depois da TV.
- Pontos a resolver: o projeto do Tubo-CRT é Java (precisa do plugin Kotlin), o serviço de acessibilidade precisa ser um só (juntar com o CrtAccessService), permissão de captura de tela, e o APK passa de ~45 MB pra ~100 MB.


## Atualização 4 (depois de testar a TV)
- TV: vídeo agora PREENCHE o vidro (corta as pontas). Botão de 4 cantinhos nos controles troca entre Preencher, Esticar e Ajustar (com faixas pretas); a escolha fica salva (tv_fill). Moldura nova em alta qualidade (foto Anime4K).
- Painel: faixa dos botões agora tem só GAVETA e TV LISTA. A gaveta abre e mostra os 6 botões (APAGAR, FOTO, MAX, PARAR, GELO, RAM); a setinha no alto fecha. TV LISTA abre a TV já na aba Pastas (playlists), escolhe e toca sem abrir o app. Espaço pra futuros botões na faixa (medalhas, os 3 modos do OCR Auto Clicker).
- Fundo do painel sem quadriculado (filtro bilinear no shader).
- Ícone do app: só a TV, sem fundo preto (cor de fundo do ícone adaptativo agora é transparente).
- Pato que dança com a música: gif novo (duck-dance.gif), fundo removido, 48 quadros.
- Espada e pato a 50-60 fps (postInvalidateOnAnimation). Rastro da espada: faixa afunilada em 3 camadas verdes + 3 cópias fantasma (pós-imagem, como no PDF do ataque de profundidade) + o rastro do arquivo na estocada.

## Atualização 5
- Céu do dia com capa escura (padrão 22%, slider "Escuridão do céu do painel" em ▦, de 0 a 60%).
- Rastro da espada sai do meio da LÂMINA (a parte azul), nunca do cabo, como no gif do jogo (2026_11_13_12_59_53.gif). O rastro do Alucard que aparece no gif NÃO é usado.

## Atualização 6 (gaveta de verdade)
- O painel voltou ao desenho de antes (6 botões em duas colunas, nomes embaixo). Entre a hora e as colunas ficaram 2 botãozinhos: TV LISTA e GAVETA.
- GAVETA: o Gilberto escolhe em ▦ > "Botões da gaveta" quais dos 6 (APAGAR, FOTO, MAX, PARAR, GELO, RAM) vão pra dentro dela (preferência drawer_mask, um bit por botão). Os que ficam no painel reorganizam as casas sem buracos. A gaveta aberta cobre as duas colunas, com borda dourada e uma setinha pra fechar. Padrão: gaveta vazia (painel igual ao de antes).

## Atualização 7 (começou o jogo)
- TV: sempre inteira dentro da tela (com as perninhas): recalcula a área útil (sem a barra de navegação) ao girar o celular, a cada toque e ao redimensionar.
- Painel: mais espaço entre o botão de girar e o nome (VOL/BRI) e entre o relógio e os botõezinhos TV LISTA / GAVETA.
- Gaveta: 8 casas (4 linhas x 2). As duas primeiras são fixas: MEDALHAS (abre o 2º painel) e CLICKER (3º painel, ainda em construção). Depois vêm os botões que o Gilberto escolheu pra gaveta.
- Painel de medalhas (MedalPanel): placar (versículos, kills da rodada e total, nível e EXP), medalhas de OURO e RGB (apagadas até achar os patos pet; prefs medal_gold e medal_rgb) e lista de livros com o progresso de versículos. Arrasta pelo título, rola a lista com o dedo.
- Jogo v1 (GameState, Medals): cada pato morto soma kill e EXP (floor(log2(2*60/nível)), mín. 1; 100 EXP por nível, máx. 99). Subiu de nível: som level_up.mp3 e "LEVEL UP!". Nível 50+ usa o modelo B da espada; o tom do rastro sobe nos níveis 50, 80 e 90. O placar aparece no alto do céu do painel ("LV n  K rodada/total").
- Medalha por versículo: o versículo mostrado no balão é sorteado só entre os que ainda não deram medalha (padrão escolhido por mim, o Gilberto não respondeu); a referência ganha "(nova medalha!)". Bits salvos em medals_bits (Base64).
- Falta: vida e tamanho dos patos, corações/3 vidas/game over, boss aos 100 kills, Renascer com buffs, patos de cor (azul, verde, vermelho), RGB e Ouro com pets, patos com poder, painel do Auto Clicker, ataque de profundidade (nível 70+), zerar kills da rodada no game over.

## Atualização 8
- Bob discoteca saiu: no lugar entrou o Ned Flanders dançando (gif novo, 100 quadros; internamente a chave continua "disco").
- Partes brancas dos gifs limpas quadro a quadro: Papyrus (calombo branco entre as pernas), pato de boné (bloco branco entre as pernas) e borda branca do pato da espada. Ainda pode sobrar um pontinho aqui e ali; a fonte é pequena. Dica: o Gilberto tem o Anime4K; se aumentar os gifs originais e mandar, eu uso.
- Pato da espada e espada azul agora carregam em resolução cheia (antes era metade) e usam mipmap (menos "pixels" ao diminuir).
- Pato da espada menor (56dp; a espada tem 112dp). Boss grande e pets bem pequenos ficam para o jogo.
- Tiro de ricochete: depois de 3 a 5 erros seguidos (ou, de longe, 35% das vezes) a espada gira, mira numa parede "espelhando" o pato, bate, pega 1.7x de velocidade e passa a mirar o pato (não erra).
- Espada pesada (não lenta): acelera e gira menos rápido, a estocada arranca devagar e ganha velocidade, trava um instante no impacto (hit-stop) e demora um pouco pra parar.
- Alucard sumiu da cena (só boss no jogo, depois de 1000 kills, 5% de chance; Puxa-Frango 2,5%).
- Batalha da noite com a espada DO PAINEL (o Bob de noite sai do painel e some de lá): barras de vida, combos de 1 a 4 golpes, defesas (30%), revide, até uma morrer. Quem vence comemora; a espada do painel volta voando (ou renasce no lugar uns segundos depois, se perder); a espada dos patos renasce em outro ponto da tela.
- Sol do painel de volta (o do gif foi apagado do céu) e continua indicando a hora. Letras do painel um pouco mais negrito.
- Sons mais baixos (efeito padrão 35%, slider "Volume dos efeitos" em ▦; level up usa o mesmo volume).
- Ícone novo do app: a TV cinza de antenas (NOVA_CAPA_DO_APP).
- Painel de medalhas desliza de trás do painel principal, ligado por 2 canos de cobre (cano.png), e fecha junto com o principal. Falta: painel de cima (Clicker) e o desenho das placas de madeira dos vídeos; referências em PAINEL_DE_CONTROLE (3 vídeos + exemplo).
- Versículo fica bem mais tempo na tela: 20 a 90 s conforme o tamanho (antes 12 a 45 s). Slider "Tempo do versículo na tela" em ▦ (50 a 300%, padrão 100%).

## Atualização 9
- Painel secundário (medalhas) 22% menor e alinhado com o principal (a janela dele não usava FLAG_LAYOUT_IN_SCREEN, então saía mais baixa). 3º painel (ClickerPanel) criado EM CIMA do principal, menor, com 3 canos verticais e os 3 modos (alvo único, multi alvos, OCR) ainda sem função; abre pelo botão CLICKER da gaveta.
- Pingu (pingu_50fps.gif, 17 quadros a 20 ms) no lugar do Bob do painel de dia.
- Ícone: tirado o ícone adaptativo (o One UI pinta de preto o fundo transparente). Agora é o ícone comum (PNG da TV cinza), que o launcher enquadra como nos outros apps. Pra ficar sem moldura nenhuma: Ajustes do Samsung > Tela inicial > Molduras de ícones > "Somente ícones".
- Versículos coloridos pelo falante (VerseStyler): fala depois do travessão; Jesus = vermelho, Deus/SENHOR = azul, grandes profetas = dourado, discípulos = verde escuro; sem dono: evangelhos = vermelho, livros dos profetas = azul, cartas = verde. Livros dos profetas ficam dourados e as cartas verde escuro. Letreiro "VELHO TESTAMENTO" / "NOVO TESTAMENTO" em cima de cada versículo.

## PEDIDOS AINDA NÃO FEITOS (próxima conversa)
1. ESTÚDIO DE GIFs (opção em ▦): o Gilberto escolhe um GIF, escolhe QUAL desenho trocar (Bob de dia, os 3 dançarinos, Bob MAX, espada azul do painel, espada dos patos modelos A e B, pato alvo) e o app faz tudo sozinho: tira o fundo, mostra todos os quadros, ele toca nos pontos brancos que sobraram e eles são apagados (e "aplicar em todos os quadros"). Depois salva em filesDir/custom/<chave>.png + .json e o app passa a usar esse arquivo no lugar do original (SpriteSheet.load e o carregador do BobPanel olham primeiro a pasta custom; pref sprites_rev dispara o recarregamento). Botão "voltar ao original" por desenho.
   Ideia técnica: decodificar o GIF com android.graphics.Movie (setTime + draw), preflood do fundo pelos cantos com tolerância, tirar borda branca, recortar pela união dos quadros, montar a folha (máx. ~20 MB), borracha por toque (flood fill por semelhança de cor) e pincel; desfazer.
2. BIBLIOTECA DE EFEITOS por desenho (desenhados na hora, em Effects.java): Raio, Fogo, Gelo, Vento, Brilho, Sombra, Estrelas, Arco-íris, com intensidade; escolhidos no Estúdio (prefs fx_<chave> e fxi_<chave>).
3. LUPA no painel (botão na gaveta): um quadrado (moldura) que o Gilberto arrasta pela tela + uma janela de visualização ampliada ao vivo, com uma barra vertical (pra cima = mais zoom, pra baixo = menos zoom). Captura por MediaProjection (pede permissão uma vez; serviço em primeiro plano tipo mediaProjection; ImageReader + VirtualDisplay), a moldura mostra a região e a janela de visualização fica separada dela (senão a captura enxerga a si mesma). Ele é meio cego: botões grandes e letras grandes.

## Atualização 10
- Leitor de PDF em forma de livro (BookActivity + BookView), aberto em ▦ > "Biblioteca de livros (PDF)": estante (PDFs avulsos ou pastas, segura pra tirar), capa de couro, duas páginas com sombra no miolo, folha que vira (toque nos lados ou arraste), zoom A−/A+, 1 ou 2 páginas, cores (normal, papel creme, noturno), ir pra página, lembra a página de cada livro. Usa o PdfRenderer do Android.
- Espada dos patos parada: não passeia mais; só sai do lugar quando tem pato. Sem curvas: tudo em linha reta (perseguição e luta).
- Batalha da noite reescrita no estilo Vagabond: faixas de cinema, vinheta, jogo de pernas em passos curtos, tensão, estocada, finta, golpe duplo, defesa, desvio, contra-ataque, corte fundo em câmera lenta com respingo de tinta, riscos de corte brancos, golpe final com as duas se cruzando e uma caindo.

## Atualização 11 (versionCode 16) — Mini Bíblia, dublagem, cores seguras
- versiculos.txt = arquivo do Gilberto (versiculos_formatado_v6.txt) COPIADO SEM ALTERAR (conferido byte a byte). O app aprende o formato: "Livro, capítulo N, versículo 1. texto" e "Versículo M. texto" (30310 linhas, 1189 capítulos).
- Painel 2 virou a BÍBLIA (BiblePanel): capa de couro "BÍBLIA — Edição por Gilberto", livros, capítulos, leitura com letra A−/A+, cores das falas, progresso lido/ouvido (bible_read), ⤢ tamanho grande, medalhas OURO/RGB na capa; medalha da Bíblia completa só na capa quando 1189/1189.
- Dublagem: NÃO mexe nos arquivos. Reconhece pelo número da frente (0001..1189). ▦ > "Dublagem da Bíblia": importar ZIP(s) (copia os MP3 com o mesmo nome) ou escolher pasta (sem copiar). Toca em ordem Gn→Ap, pausa, parar, anterior/próximo, barra para pular, texto acompanha (verso destacado e rolagem).
- VerseStyler: só pinta quando o sujeito é o 1º nome antes do travessão (Yahusha, Elohim, Yahuah, profetas no AT, discípulos no NT). Pilatos/"ele"/vários travessões = sem cor. Cores configuráveis em ▦ "Cores das falas".
- Animação dos painéis 2 e 3 agora pela GPU (translation/alpha), sem updateViewLayout por quadro.
- PENDENTE: módulos do theWord (.ont/.ot/.nt: precisa de um módulo de exemplo para calibrar a versificação), capas de músicas/PDF, painel 4, opções por categorias com ⚠️, log de versões, FPS, voz para PDF (RVC), duelo (coroa/roleta/fúria), GIF Studio, lupa.

## Atualização 12 (versionCode 17)
- Painel principal NÃO fecha mais sozinho (era 10 s). Opção ▦ "Painel fecha sozinho..." (padrão desligado).
- Dublagem agora vive em BibleAudio (fora do painel): fechar o painel não para o áudio; wake lock; ■ para; no modo manual segue em ordem Gn..Ap.
- Sem versículo aleatório: balão da espada mostra versículos em ordem (verse_seq). A cada 30 min (opção ▦, 5-180 min) abre o painel + Bíblia no próximo capítulo da fila (bible_seq = último ouvido + 1) e toca a dublagem (só 1 capítulo por vez).

## Atualização 13 (versionCode 18)
- Capa nova da Bíblia (assets/bible_cover.png, esticada fina e alongada) com as medalhas OURO/RGB nos pomos redondos das espadas; medalha da Bíblia completa no centro do portão (só quando 1189/1189). As chaves medal_gold/medal_rgb ainda não são concedidas por nada (regras a definir).
- Espada do Capítulo (assets/rapier.png): aparece no leitor quando o capítulo ainda não foi ouvido, explicação curta, pega fogo em espiral (3 fios) e apaga quando o capítulo é ouvido/lido.
- Bíblia LIVRE: depois de abrir (1,3 s) solta dos canos, painel principal sai da tela, arrasta pelo título, só fecha no X dela; no 30 min/50 patos abre sozinha (showFree).
- Gatilhos: a cada 50 patos mortos (kills total % 50) e por tempo escalonado X, 2X, 3X, 4X (30 min, 1 h, 1 h 30, 2 h; fica em 2 h; bible_stage). Sempre o próximo capítulo em ordem (bible_seq).
- Cores v2 (VerseStyler): fala só recebe a cor de Deus/Jesus/profetas/discípulos quando o dono é certo; falas de outras pessoas ganham a cor "outras" (col_other); nomes pintados (col_names). Testado no texto real: 1199 falas de dono certo, 4152 de outras pessoas, ~19,8 mil nomes.
- Painel principal não fecha sozinho (v17).

## IDEIAS ANOTADAS (NÃO FAZER AINDA) — pedido do Gilberto
- Trazer mais efeitos para o filtro de tela, tipo HDR e outros ("efeitos de lá").
  Possíveis para estudar quando ele mandar fazer: HDR falso (curva de contraste/realce de brilho e cor), bloom/brilho nas luzes, realce de cor/saturação, nitidez, vinheta, curvatura da tela, desfoque de movimento, granulado de filme, aberração de cor.
  Cuidado: o filtro é uma sobreposição (overlay) e não consegue mudar os pixels de outros apps; efeitos que precisam ler a tela exigem captura (MediaProjection) e OpenGL (o mesmo caminho da lupa e do olho de peixe). Perguntar a ele quais efeitos exatos quer e se aceita a captura de tela.

## IDEIA ANOTADA (NÃO FAZER AINDA) — explicação da Bíblia versículo por versículo
- Pedido do Gilberto: explicação básica de cada versículo, "bom para não errar" (ajuda a entender o texto).
- Ideias de como ficaria: botão no leitor (por versículo ou por capítulo) que mostra a explicação embaixo do versículo; opção de ligar/desligar; letra ajustável como o resto do leitor.
- Fonte do conteúdo: NÃO inventar nem gerar explicações em massa (são ~30 mil versículos e erro doutrinário é o que ele quer evitar). Fazer como a dublagem: o app só IMPORTA um arquivo que ele fornecer (txt/zip), no formato que ele escolher, sem alterar nada. Perguntar a ele qual é a fonte e o formato (por versículo "Livro cap:ver", por capítulo, por livro).
- Se a fonte for outra tradução/comentário, combinar com o tema dos módulos do theWord (também anotados): podem usar o mesmo importador.
- ATUALIZAÇÃO da ideia das explicações: o Gilberto quer que o CLAUDE escreva, um capítulo por vez, quando ele pedir ("próximo capítulo"). Regras: explicação básica e simples (quem fala, onde, o que acontece, palavras difíceis), sem doutrina de denominação, usando os nomes da edição dele (Elohim, Yahuah, Yahusha); marcar o que for incerto; ele revisa. Escala: 1189 capítulos / ~30 mil versículos = muitas mensagens; começar por livros que ele escolher. Formato do arquivo importável: uma linha por versículo "Livro cap:ver | explicação" (o app casa pelo livro/capítulo/versículo do texto dele). Guardar o arquivo acumulado e entregar sempre completo no zip/arquivo separado.

## Atualização 14 (versionCode 19)
- Bug da espada (vídeo 25/11): ao abrir/fechar o painel a espada (Bob da noite) aparecia deslocada por 1-2 quadros (pulava para cima/esquerda). Causa: a janela muda de tamanho/lugar um instante depois do pedido e o desenho usava o lugar "pedido" (winX/winY). Correção: desenhar pelo lugar real da janela (getLocationOnScreen -> drawOX/drawOY) em onDraw/drawBob.
- Capa da Bíblia: sem o título "BÍBLIA" e sem "Edição por Gilberto"; a arte preenche o painel inteiro (sem moldura de madeira); botões ⤢ e ✕ sobem no topo; medalhas nos pomos das espadas.

## Atualização 15 (versionCode 20) — ícones do Gilberto, capa limpa, cobre, espada
- 34 botões desenhados pelo Gilberto cortados da folha (assets/ic/NN_nome.png, ordem do Guia v2) + Icons.java. Aplicados: 6 botões do painel (foto, apagar, ram, max, parar, gelo), gaveta, TV LISTA, BÍBLIA, CLICKER, botões do painel da Bíblia (voltar, expandir/minimizar, fechar, anterior, play/pause, stop, próximo, A−, A+). FALTA aplicar: leitor de PDF (BookActivity/BookView), TV (TvView), transporte da música e botão de opções ▦ do painel, dial 22 nos knobs VOL/BRI, confirmar/cancelar/menu/estante/alerta/paginas (30)/opcoes(31).
- Ícone do app: TV CRT cinza do Gilberto (mipmaps e assets/tv_icon.png). Gaveteiro (menu de Opções) ainda NÃO aplicado como fundo.
- Opções: interruptores e botões em cobre texturizado com pingo escorrendo (copper_*.png), sem o verde-água.
- Capa da Bíblia limpa: só a arte + medalhas; tocar abre os livros, segurar continua a leitura; progresso/dublagem foram para o topo da lista de livros.
- Espada deslizando: causa provável = animação de janela do Samsung ao mudar de tamanho. Agora: windowAnimations sem animação (NoWindowAnim) e, quando o tamanho muda (abrir/fechar painel), a janela é removida e recolocada já no tamanho final (pode piscar 1 quadro). Se ainda deslizar, plano B: painel em janela separada do Bob.

## Atualização 16 (versionCode 21)
- Leitor de PDF mais rápido: fila de prioridade no PdfRenderer (1 thread): páginas visíveis primeiro, versão rápida de 500 px aparece quase na hora e depois a nítida (limite 1800 px); vizinhas depois. Barra do leitor com os desenhos (anterior, próximo, A−, A+, 1⇄2 = paginas, Cor = dial, Estante).
- Música do painel (anterior, tocar/pausar, próxima) com os desenhos do Gilberto.
- Opções organizadas em 5 GAVETAS (arte do gaveteiro cortada em assets/drawer_1..5.png): Tela e CRT; Painel, Bob e espada; Bíblia; Livros, vídeo e música; Sistema e extras. Visual cobre/pingo removido (voltou o antigo). Botão "◀ Gavetas" volta ao gaveteiro.
- Cores: citações entre aspas “...” ficam na cor de quem falou (Elohim/Yahuah/Yahusha/profetas/discípulos), inclusive "E disse também:". Paleta de 68 cores (12 matizes x 5 tons + 8 cinzas) para escolher a cor de cada fala.
- Registro de mudanças (logs) dentro do app: Opções > Sistema e extras > "Registro de mudanças (logs) e versão" (lê assets/logs.txt = cópia do PLANO.md; REGERAR a cada versão).

## PLANOS DO GILBERTO PARA O FUTURO (anotado a pedido dele, NÃO FEITO)
- Quando tudo estiver 100%: apagar o GitHub atual e criar outro com o app organizado; por isso o app precisa ter os logs dentro (feito).
- Lançamento público: REMOVER todos os GIFs com direitos autorais (Pingu, Ned Flanders, Shaggy/Carl, etc.) e REMOVER as músicas embutidas; o usuário escolhe o próprio GIF (GIF Studio) e a própria música.
- EFEITOS: tela com quadradinhos; tocar num quadrado abre TODAS as configurações daquele efeito; pelo menos 20 efeitos (HDR, bloom, etc. — ver "IDEIAS ANOTADAS").
- Ainda falta aplicar os desenhos: TV (TvView), disco VOL/BRI (dial), confirmar/cancelar/menu/alerta, botão ▦ do painel; usar o ícone do desenho nos botões de 'Botões da gaveta'.
- Explicação dos versículos (Claude escreve um capítulo por vez + botão + para o Gilberto escrever a dele) — só quando ele mandar anotar/começar.

## Atualização 17 (versionCode 22)
- Ícone 35 (lupa com A) cortado da folha nova: assets/ic/35_lupa.png. Usado no botão de zoom do leitor de PDF (1x -> 2x -> 3,5x -> 1x). Também reservado para a futura lupa de tela (MediaProjection).
- Disco do volume/brilho: o desenho "dial" agora é o corpo dos botões VOL/BRI do painel (antes estava, por engano, no botão "Cor" do leitor). "Cor" do leitor agora usa o ícone "opcoes".
- Estante de PDFs com abas "Livros (N)" e "Pastas (N)": a aba Pastas navega como a lista da TV (entra na pasta, subpastas, PDFs, botão ◀ Voltar, tecla voltar do celular sobe um nível; "PDFs avulsos" vira uma pasta).
- Leitor de PDF: zoom com os dedos (pinça, até 5x; render até 2200 px quando o zoom passa de 1,6x), arrastar com 1 dedo move a página ampliada, 2 dedos não viram a página.
- FALTA: desenhos nos controles da TV (anterior, tocar, próximo, tela cheia, fechar, lista) e lupa de tela.

## Atualização 18 (versionCode 23)
- Vídeo do Gilberto (27/11, leitor de PDF): ao dar zoom com os dedos a página ficava PRETA por instantes. Causa: a cada quadro da pinça o app pedia uma largura nova de render, enchia o cache e expulsava a versão boa. Correção: larguras fixas (500/900/1400/1900/2400), mostra sempre a versão mais parecida que já existe, não pede página pesada durante a pinça (pede ao soltar), limite 1900 em duas páginas e 2400 em uma, cache 80 MB.

## Atualização 19 (versionCode 24) — modo mangá + ⚠️ + TV
- MODO MANGÁ no leitor: lê da direita para a esquerda (1ª página/capa à direita, setas e toques/arrastos invertidos, troca de página direto sem a folha virando), memória por livro (manga_<chave>), botão "Mangá ✓" na barra. Aceita CBZ/ZIP com imagens jpg/png/webp na ordem natural dos nomes (1, 2, 10); CBZ já abre no modo mangá. Imagens de tamanhos diferentes (páginas duplas) não esticam. Fontes de página: PdfSource e ZipSource (ZipFile via /proc/self/fd; se falhar usa a cópia temporária que já existia).
- Estante: "+ Adicionar PDFs / mangás (CBZ)" (seletor aceita qualquer arquivo, filtra por .pdf/.cbz/.zip); abas Livros/Pastas também listam CBZ.
- NÃO tem: CBR (RAR), modo vertical contínuo (webtoon), pasta de imagens solta.
- Opções: ⚠️ ao lado de cada opção explicando tudo o que ela faz (tabela EXPLAIN em MainActivity).
- TV (TvView): menu, fechar, tocar/pausar, anterior, próximo e tela cheia com os desenhos do Gilberto (embaralhar continua desenhado por código).

## PENDÊNCIAS (estado em 28/11)
FEITO nesta rodada: ⚠️ por opção, desenhos na TV, modo mangá.
AINDA NÃO FEITO: lupa de tela (MediaProjection), GIF Studio, duelo da noite (coroa, roleta, fúria), efeitos/HDR (20 quadrados), capas de música e PDF por internet, painel 4 (lista de músicas/PDFs com capas), temperatura do celular e contador de FPS, tamanho mínimo/máximo da letra, voz para ler PDF, modos do Clicker (alvo único, multi alvos, OCR), olho de peixe na TV, mecânicas do jogo dos patos (vida, corações, chefe aos 100, Renascer), explicações dos versículos, módulos do theWord, medalhas OURO/RGB (regra de ganhar), remover GIFs/músicas com direitos autorais para a versão pública.
Voz para PDF (resposta dada ao Gilberto): o modelo RVC (.pth + .index) NÃO roda dentro do app (precisa de PyTorch, GPU/CPU forte e de uma fala-base para converter). Caminho viável: gerar os áudios no computador/Colab e importar como a dublagem; ou usar a voz de leitura do próprio Android (TTS) para ler o PDF em voz alta.

## Atualização 20 (versionCode 25) — leitura em voz alta, FPS, temperatura
- Leitor de PDF/CBZ: botões "🔊 Ler" / "⏹ Parar" e "Voz 1x" (1, 1.25, 1.5, 0.85). Fluxo: página -> OCR (ML Kit, offline, text-recognition 16.0.1) -> voz do Android (pt-BR) -> próxima página; já faz o OCR da página seguinte enquanto fala; páginas sem texto são puladas. Código em ReadAloud.java (interface Host para o BookView).
- NOVA DEPENDÊNCIA: app/build.gradle (dependencies com ML Kit) + gradle.properties android.useAndroidX=true. Se o build falhar, o erro mais provável está aqui. APK fica maior (~+10-15 MB).
- PLANO DA VOZ PIPER: o Gilberto vai gravar ~2 h de fala limpa e treinar no Colab (fine-tuning de uma voz pt-BR). Quando trouxer o .onnx: trocar TextToSpeech por Piper dentro de ReadAloud (precisa de biblioteca nativa; testar com ele). Escrever também o caderno do Colab (converter MP3, cortar em trechos de 2-15 s, transcrever, corrigir, treinar) quando ele pedir.
- Opções (Sistema e extras): "Temperatura do celular" e "Mostrar FPS no painel" (FPS aparece abaixo de CEL no céu do painel).

## Atualização 21 (versionCode 26) — mangá CBZ em português ficava pequeno
- Bug (prints do Gilberto, One Piece PT): o tamanho da página vinha da 1ª imagem do CBZ; como a capa era larga, todas as páginas em pé ficavam pequenas no meio de uma área enorme (o CBZ em inglês, com capa em pé, ficava certo).
- Correção: tamanho da página = MEDIANA das páginas em pé (todas as imagens têm a proporção lida ao abrir); FOLHAS DUPLAS DINÂMICAS no CBZ: capa sozinha, imagem larga (proporção > 1,1) ocupa a folha inteira, o resto em pares, página sozinha quando a seguinte é larga (buildSpreads, testado). Troca de página direta nesse modo; "Página(s) x-y" acompanha. PDF continua como antes.
- (v25 junto): leitura em voz alta com OCR, FPS e temperatura — ver Atualização 20.

## Atualização 22 (versionCode 27) — EPUB, texto e Pasta da Sabedoria
- Novos formatos na estante: EPUB (livro digital), TXT e HTML. Abrem em EpubActivity (WebView sem rede: o conteúdo sai do próprio arquivo, sem JavaScript). Barra: capítulo anterior/próximo, A−/A+ (zoom de texto), lupa (110/170/230%), Cor (normal / papel creme / noturno), Ler (voz do Android com o TEXTO de verdade, sem OCR), Voz 1x, Estante; pinça com os dedos; tocar nas laterais passa a tela (no fim do capítulo vai para o próximo); meio mostra/esconde a barra; lembra capítulo e posição. TXT é dividido em capítulos de ~20 mil letras (UTF-8 ou Latin-1).
- Bug dos prints: o EPUB era tratado como PDF ("Não consegui abrir esse PDF"). Agora cada arquivo tem um tipo (Entry.kind: 0 PDF, 1 CBZ/ZIP, 2 EPUB, 3 texto).
- PASTA DA SABEDORIA: /storage/emulated/0/Pasta da Sabedoria, criada pelo app depois da permissão "acesso a todos os arquivos" (botão 🔓 na estante; Android 9/10 pede a permissão de armazenamento normal). Aparece sempre como 1ª pasta da aba Pastas com o ÍCONE DA TV CRT; dentro dela dá para criar subpastas ("➕ Nova pasta aqui") e todos os livros dela aparecem na aba Livros. Livros dessa pasta não são removidos pelo app (são arquivos de verdade).
- Limite técnico: o ícone da pasta em OUTROS apps (ZArchiver, Arquivos) é escolhido por eles; o app só mostra a TV dentro dele.
- NÃO tem ainda: MOBI/AZW3 (Kindle), FB2, DJVU, CBR (RAR).

## Atualização 23 (versionCode 28)
- Formatos: o Gilberto confirmou que só precisa de PDF e EPUB (CBZ do mangá continua; TXT/HTML ficam de brinde). Não fazer MOBI/FB2/DJVU/CBR.
- Pasta da Sabedoria não aparecia na memória interna (print do ZArchiver, raiz sem ela): ela só era criada depois da permissão "acesso a todos os arquivos" e de abrir a estante. Agora o app PERGUNTA LOGO ao abrir (uma vez, depois do pedido de áudio) com explicação, cria a pasta assim que a permissão volta (MainActivity.wisdomCheck / BookActivity.onResume) e há um botão em Opções > Livros, vídeo e música > "Pasta da Sabedoria". Ajudante: Wisdom.java.

## Atualização 24 (versionCode 29)
- Bug (prints 30/11): "Nova pasta aqui" na Pasta da Sabedoria dava "Não consegui criar a pasta" e a pasta não existia na raiz. Suspeita: aparelho com Android 10 (API 29): lá o armazenamento é "escopado" e a raiz da memória não aceita criar pasta. Correção: android:requestLegacyExternalStorage="true" (vale no Android 10 mesmo com targetSdk 33; Android 9 usa a permissão normal; Android 11+ usa "acesso a todos os arquivos"). Mensagens de erro agora mostram o diagnóstico (Wisdom.diagnose: versão do Android, permissão, pasta existe, consigo escrever). A linha da pasta diz "(ainda não criada)" quando não existe. SE AINDA FALHAR: pedir o print com o diagnóstico; plano B = o usuário escolhe a pasta pelo seletor do Android (SAF) e o app cria subpastas com DocumentsContract.createDocument.
- O aparelho do Gilberto é antigo e não tem voz de leitura do Android ("Este aparelho não tem voz de leitura instalada"): a leitura em voz alta só vai funcionar com a voz Piper do app (ou com áudios gerados no Colab e importados). O aparelho aceitou APK arm64 (Komikku arm64-v8a), então é 64 bits.

## Atualização 25 (versionCode 30) — dados do aparelho (relatório dumpstate de 01/12)
- Aparelho do Gilberto: Samsung Galaxy A9 (2018) SM-A920F, Android 10 (API 29), 6 GB de RAM, Snapdragon 660, arm64-v8a. Versão do app instalada no relatório: 28 (sem o sinalizador de armazenamento antigo -> confirma por que a pasta na raiz não era criada; a v29 tem requestLegacyExternalStorage).
- Leitura em voz alta: o relatório mostra que a voz PADRÃO do aparelho é a "Samsung TTS" (com.samsung.SMT), que está NÃO instalada (installed=false), enquanto o Google TTS (com.google.android.tts 3.20) está instalado. Por isso o Android respondia "sem voz". Correção: ReadAloud tenta a voz padrão, depois com.google.android.tts, depois qualquer outra instalada; se faltar o idioma pt-BR, abre a tela do Google para baixar a voz (precisa de internet uma vez).
- Para a voz Piper: 6 GB de RAM e Snapdragon 660 dão conta de uma voz de qualidade média; o aparelho é 64 bits.
- Privacidade: relatórios dumpstate têm dados pessoais; só foram lidos modelo, versão, memória, permissões do app e vozes instaladas.

## Atualização 26 (versionCode 31, v3.1) — QUARTO 3D (mini jogo novo) — PASSAGEM DE CONVERSA
Esta parte foi começada em OUTRA conversa com o Claude (outro celular/chat). Quem ler isto deve continuar daqui.

### A ideia do Gilberto (jogo só dele, não vai ser compartilhado)
- Mini jogo todo dentro de UM quarto, em 3D (visual de cubos estilo Blockbench, low-poly). Ele já tem a mesa pronta no Blockbench: mesa angular com abajur articulado, pote de pincéis, livro aberto, pilhas de livros, estante, janela, cadeira, personagem de capacete dourado com crista vermelha sentado lendo.
- Um NPC (mulher ou homem, adultos) aparece por chance. Rola troca de olhares, aparece um "zap" (chat de celular dentro do jogo) com opções de resposta pré-programadas, e uma barra de CORAÇÃO de 0 a 100. Em 100 o NPC pede para morar na casa do player e rola a cena.
- DECISÃO IMPORTANTE: as cenas são só ROMÂNTICAS E IMPLÍCITAS. Nada explícito (o Claude desta conversa não faz cena sexual/+18). Sequência combinada: olhar -> aproximar devagar -> abraço e beijo -> câmera sobe para a LUA na janela (sem tela preta, ou fade suave) -> manhã seguinte: NPC na cama com cabelo bagunçado, lençol até o peito, os dois sem graça se evitando (estado "envergonhado" por 1 a 3 dias do jogo, depois "parceiro(a)" com falas carinhosas no zap).
- A JANELA do quarto será um MINI CENÁRIO 3D dinâmico (opção 2 escolhida; PNG parado fica chato): céu que muda de cor (manhã, tarde, entardecer, noite), sol e lua num pivô que gira, estrelas só à noite, nuvens, colinas de cubos, chuva como evento aleatório (partículas + gotas no vidro + som). A luz do quarto segue o sol; à noite só o abajur acende. O céu do painel do Bob (sky_day/sky_night) e o relógio já existem e podem ser reaproveitados.

### O que já foi feito (v3.1)
- RoomActivity.java (novo, ETAPA 1): GLSurfaceView com OpenGL ES 2.0 puro (SEM biblioteca nova, build.gradle não mudou). Mostra um cubo colorido girando; arrastar o dedo gira. SÓ para provar que o 3D roda. TESTADO PELO GILBERTO NO A9: "rodou de boa".
- AndroidManifest: registrada a RoomActivity (tema Material NoActionBar, igual BookActivity/EpubActivity).
- MainActivity: botão "Quarto 3D (teste)" nas Opções, logo abaixo de "Biblioteca de livros", abre a RoomActivity.
- app/build.gradle: versionCode 31, versionName 3.1.
- Nada do resto do app foi mexido. O quarto fica isolado na RoomActivity para não quebrar o Tubo CRT.

### Plano em etapas (cada uma testável no aparelho)
1. [FEITA] Cubo girando (prova do OpenGL).
2. Carregar a MESA do Blockbench: ler o arquivo .bbmodel (JSON: cubos, origem, rotação, UV, textura em base64 ou PNG, keyframes) e desenhar no lugar do cubo, com câmera orbital pelo dedo. ESPERANDO o Gilberto mandar o .bbmodel (File -> Save Project no Blockbench) e a textura.
3. Quarto inteiro (paredes, chão, cama, porta, janela) + luz + janela dinâmica (ciclo dia/noite, lua, estrelas, chuva).
4. NPC: carregar modelo com ossos nomeados (cabeca, braco_dir, braco_esq, cabelo, etc.) e tocar animações do Blockbench (idle, andar, olhar, aproximar, beijo, acordar, vergonha, desviar_olhar, mexer_cabelo). Rosto "corado" = trocar textura.
5. Zap (chat do celular), barra de coração 0-100, estados (desconhecido, conversando, apaixonado, morando, envergonhado, parceiro) e cenas, salvando no SharedPreferences "crt" (o mesmo do app).

### Dicas técnicas
- Sem engine: é Java puro + Canvas no resto do app; o quarto usa OpenGL ES 2.0 (suportado pelo A9). libGDX só se ficar pesado demais.
- Ossos do Blockbench com nomes limpos, sem acentos, para o código achar pelo nome. Texturas pequenas. Modelos em assets/.
- Lembrar: o código é escrito SEM compilador. Se o GitHub der erro de build, o Gilberto cola o log e corrige-se.
- Aparelho de teste continua o Galaxy A9 (2018), Android 10, Snapdragon 660.

## Atualização 27 (versionCode 32, v3.2) — QUARTO 3D, ETAPA 2: A MESA
- Segundo aparelho de teste do Gilberto: Samsung Galaxy J6+ (mais fraco que o A9). O cubo da etapa 1 rodou leve nele. O jogo precisa rodar bem nos dois; se pesar, criar opção de qualidade (baixa/média/alta) e reduzir a textura props.png de 2048 para 1024.
- NOVO BbModel.java: leitor de .bbmodel (formato livre, versão 5.0). Lê cubos e MESHES (a mesa tem 21 cubos + 149 meshes, ~5.800 triângulos), as 2 texturas embutidas em base64 (mesa_madeira.png 64x64 e props.png 2048x2048) e agrupa os triângulos por textura. UV é dividido por uv_width/uv_height da textura (64), não pelo tamanho do PNG. Normais por método de Newell (456 faces têm área zero e não aparecem). NÃO lê ainda rotação, origem de grupo nem animação (a mesa não usa nada disso; entra na etapa do NPC).
- RoomActivity.java reescrita: mostra a mesa (assets/Mesa_v3.bbmodel) centralizada, escala 1/16, luz direcional simples, sem culling (aparece dos dois lados; a luz vira a normal pelo gl_FrontFacing). Um dedo gira a câmera, pinça aproxima/afasta (1,2 a 9), gira sozinha até o primeiro toque. Se der erro ao carregar, mostra um Toast com a mensagem.
- Arquivo da mesa: app/src/main/assets/Mesa_v3.bbmodel (1,6 MB). Grupos no arquivo: Tampo, Estrutura, Pernas, Livros (livro_01..10), Livro principal, Luminária articulada, Copo de lápis, Objetos de mesa. Nomes úteis para depois (acender o abajur, etc.).
- TESTE PEDIDO: abrir Opções > "Quarto 3D (teste)" e conferir se a mesa aparece inteira, com as cores/texturas certas, sem peças voando ou de cabeça para baixo. Se algo estiver espelhado ou torto, o suspeito é a ordem dos cantos das faces de CUBO (leitor, addCube) e a orientação dos eixos do Blockbench.
- Próximo: etapa 3 (quarto inteiro: paredes, chão, cama, porta, janela dinâmica).

## Atualização 28 (v3.3) — QUARTO 3D COMPLETO + TESTE DE DESEMPENHO (nosso x jMonkeyEngine)
- Modelo novo do Gilberto: assets/Mesa_Cena_Leitura.bbmodel (substitui a Mesa_v3). Quarto inteiro: piso, tapete, paredes SO NOS FUNDOS (frente aberta), janela grande (peça VIDEO_JANELA com a textura janela_video 1280x720, pronta para virar céu dinâmico), cortinas, estante, planta, vigas, mesa com livros/abajur/copo, cadeira com personagem, ventilador, lixeira, página virando. 483 peças, 54 grupos, 9,6 mil triângulos, 4 texturas.
- 3 animações no arquivo (8 s, loop): cena_completa (14 ossos), personagem_cadeira, ventilador. O app toca a "cena_completa": cadeira e personagem balançando, ventilador girando, cortinas e planta mexendo, página virando.
- NOVO BbScene.java (substitui BbModel.java): lê grupos (origem = pivô), cubos e meshes, e as animações (rotation/position/scale, linear e catmullrom). Peças fora de grupos animados vão para lotes estáticos (um por textura, ~4 desenhos); cada grupo animado (e o que está dentro) tem lotes próprios (~20 desenhos). Matriz do grupo: T(origem+pos) * Rz*Ry*Rx * S * T(-origem). Sinais do Blockbench em BbScene.ROT_SIGN {-1,-1,1} e POS_SIGN {-1,1,1}: SE a animação sair espelhada no aparelho, é só trocar esses sinais.
- NOVO OrbitCam.java (câmera de fora do quarto, um dedo gira, pinça = zoom), FpsMeter.java (FPS, pior FPS, CPU ms/quadro, RAM) e HudOverlay.java (texto no canto + botão "Carga: x1/x4/x16", que desenha a cena 1, 4 ou 16 vezes para esforçar o aparelho; o Android trava em ~60 FPS, então sem carga os dois empatam).
- DOIS BUILDS PARA COMPARAR:
  A) "nosso" (v3.3, versionCode 33, applicationId com.crtoverlay): RoomActivity com OpenGL ES 2.0 puro, VBOs, sem biblioteca nova.
  B) "jMonkey" (v3.3-jme, versionCode 34, applicationId com.crtoverlay.jme, nome "Tubo CRT jME", instala AO LADO do original): igual ao A + jMonkeyEngine 3.9.0-stable (jme3-core, jme3-android, jme3-android-native). Tem os DOIS botões nas Opções: "Quarto 3D (nosso...)" e "Quarto 3D (jMonkeyEngine...)". JmeRoomActivity (AndroidHarness) + JmeRoomApp (SimpleApplication, Lighting.j3md, Ambient+Directional). Usa a MESMA cena, mesma câmera e mesmo contador.
- POR QUE 3.9.0-stable E NAO 3.10.0-stable: a 3.10 só foi achada como beta3 (pré-lançamento) e mexeu na parte Android (AndroidHarness). Não achei "3.10.0-stable" publicado.
- RISCOS CONHECIDOS DO B: sem compilador, pode dar erro de build (colar o log). Cores podem sair um pouco diferentes (gamma do jME e luz em face de trás). Se o B quebrar o build, o A continua valendo (é só o zip A).
- COMO LER O RESULTADO: comparar "CPU ms/quadro" e "pior FPS" nas cargas x1, x4 e x16, nos dois aparelhos (A9 e J6+), e a RAM. Menor CPU ms e FPS que segura no x16 = mais otimizado. Tamanho do APK também conta (A não leva jMonkey).
- Próximo: decidir o motor pelo resultado; depois janela dinâmica (céu pela hora real + Open-Meteo na peça VIDEO_JANELA), câmera por pontos (mesa/porta/janela), NPC modular e zap.

## Atualização 29 (v3.4) — PROTÓTIPO DE JOGO: ANDAR + 1ª/3ª PESSOA
- DECISÃO: ficamos com o renderizador NOSSO (OpenGL ES). No teste x16 (153 mil triângulos) ele segurou 60 FPS e o jMonkey caiu para 29, e o nosso gasta ~20 MB a menos de RAM. O app jME pode ser desinstalado; o código jMonkey NÃO está mais no projeto.
- NOVO Player.java: boneco de cubos (cabeça, tronco, 2 braços, 2 pernas, paleta de 4 cores criada no código) com posição, direção, animação de andar e colisão simples (paredes do quarto + retângulo da mesa/cadeira; as caixas "colisao_" do modelo novo entram depois).
- NOVO GameInput.java: metade ESQUERDA da tela = joystick (onde o dedo desce), metade DIREITA = girar a câmera.
- Botão "Camera: 3a/1a pessoa" (HudOverlay): 3ª pessoa segue o boneco por trás; 1ª pessoa fica na altura dos olhos (y=17) e esconde a cabeça. Botão "Carga" e contador de FPS continuam.
- Modelos novos recebidos, ainda NÃO usados: Personagem_T_pose.bbmodel e Quarto_Realista.bbmodel.

## Atualização 30 (v3.5) — JOGAVEL COM OS MODELOS NOVOS
- Quarto agora é o Quarto_Realista.bbmodel (1.427 peças, 20,9 mil triângulos, 7 texturas, 108 grupos: banheiro, cama, sofá, estante, aparador com capacete, PC gamer...). Animação tocada: "cena_completa". O grupo "Sombras_e_luz" (decals com transparência) está IGNORADO por enquanto (o renderizador só descarta alfa, não mistura); precisa de blending para voltar.
- O jogador é o Personagem_T_pose.bbmodel (cada grupo vira osso: Cabeca, Braco_D/E (+Mao), Perna_D/E (+Pe), Tronco, Quadril). T-pose: o código baixa os braços (Rz +-80 graus) e balança braços/pernas em oposição ao andar. Na 1ª pessoa a cabeça some e a câmera fica em y=21. Frente do personagem = +Z.
- BbScene.load(ctx, asset, allDynamic): com allDynamic=true todo grupo ganha lotes próprios (usado no personagem).
- COLISÃO: assets/colisoes.json foi GERADO por script a partir dos grupos do quarto (paredes por peça, móveis por grupo, 42 caixas, limites do piso e ponto de partida). Quando o Gilberto criar cubos "colisao_" no Blockbench, trocar este arquivo por leitura direta do modelo. Raio do boneco = 2,5.
- Piso do quarto: x -64..64, z -52..37 (grande). Câmera 3ª pessoa: dist 55, alvo y=11.

## Atualização 31 (v3.6) — AJUSTES DO TESTE JOGAVEL
- Feedback do Gilberto: ficou "absurdo de massa" (alfa); no x1 roda 60 FPS (x16 e so teste de esforco, cai para ~26-33 FPS). Pediu: tirar o "clone" (a pessoa sentada na cadeira) e parar de o boneco ficar preso nas coisas.
- BbScene agora IGNORA os grupos "Personagem" (o clone da cadeira) e "Sombras_e_luz".
- Colisao afinada: raio do boneco 2,5 -> 1,5; caixas dos moveis encolhidas 1 unidade por lado (paredes continuam inteiras); cadeiras ficaram de fora das caixas. Novo botao "Colisao: ligada/desligada" (Player.noclip) para atravessar tudo nos testes.
- Proximo: joystick desenhado na tela, blending de alpha (Sombras_e_luz), janela dinamica (peça VIDEO_JANELA), NPC e zap.

## Atualização 32 (v3.7) — MESA CERTA NO QUARTO
- No Quarto_Realista as peças da mesa antiga (Tampo, Estrutura, Pernas, Livros, Livro principal, Luminária articulada, Copo de lápis, Objetos de mesa, Cadeira_Escritorio, Pagina_virando, Ventilador_Mesa, Lixeira_Mesa) estavam DESLOCADAS (x 29..94, z -77..-29, metade fora do piso) e a mesa aparecia quebrada. NÃO era bug do app.
- Solução no app: BbScene ignora esses grupos (só os de nível raiz, ROOM_SKIP_TOP) e usa BbScene.append() para juntar o arquivo Mesa_Cena_Leitura.bbmodel (mesa certa, centrada na origem) deslocado (38.1, 0, -34.1) para ficar alinhado com a cadeira do quarto (cadeira em x 34..43, z -49..-37). Funciona porque as texturas 0..3 dos dois arquivos são as mesmas. Grupos ignorados também: Personagem (o clone sentado), Sombras_e_luz e Luz_do_abajur (decals com alfa).
- colisoes.json refeito: sem as caixas da mesa deslocada e com a caixa da mesa nova.
- QUANDO O GILBERTO ARRUMAR a mesa no Blockbench (dentro do Quarto_Realista), remover ROOM_SKIP_TOP, o append e voltar ao arquivo único.
- Lembrete: a figura que aparece "sentada" na cadeira nos prints com colisão desligada é o BONECO DE JOGO que entrou na cadeira.

## Atualização 33 (v3.8) — TROCA DE PERSONAGEM, PULO, CAMERA LIVRE E A FERNANDA
- Dois personagens no quarto ao mesmo tempo (estilo GTA, mas sem roda): você controla um e o outro fica parado onde foi deixado. Botão "Personagem: Homem/Fernanda" troca; a câmera DESLIZA até o outro e faz um zoom-out suave (Player.switchT). Player.ALL[2], Player.active, Player.I (ativo). Se a Fernanda não carregar, aparece um aviso e a troca fica desativada (Player.second=false).
- Fernanda_animada_v7.bbmodel (assets/Fernanda_animada.bbmodel): 120 peças, ~88 mil triângulos (pesada: Cabeca 49 peças, Mao_D/E 22 peças cada), 5 texturas, UMA animação "walk" (1 s, loop). O app toca a animação por keyframes: andando = walk; correndo (joystick no fim) = walk acelerado 1,7x; parada = o instante da walk em que as pernas ficam mais retas (idleT, calculado no carregamento); no ar = congela. Quando vierem "idle", "correr" e "pular" de verdade, trocar a lógica para tocar por nome.
- IMPORTANTE (conteúdo): o modelo da Fernanda contém um grupo de anatomia explícita (Anatomia_vulva_adulta) e seios nus por baixo de sutiã/calcinha (peças sutia_pequeno e calcinha_pequena). Decisão do projeto: o jogo é IMPLÍCITO. O app IGNORA o grupo Anatomia_vulva_adulta (BbScene) e mostra a personagem com a roupa íntima modelada. Não reativar. Sugestão: criar roupas (camiseta, short...) como grupos separados.
- Botão PULAR (canto direito): sobe e cai com gravidade; sem colisão por cima de móveis ainda. Câmera agora cicla 3a -> 1a -> LIVRE: na livre a câmera voa (joystick move, dedo direito gira) e os personagens ficam parados.
- Corrida do homem: joystick até o fim = 1,6x de velocidade (balanço procedural do código).

## Atualização 34 (v3.9) — IMPORTADOR DE PERSONAGENS (o Gilberto tem ~10)
- Motivo: o Gilberto tem 10 personagens e quer importar SOZINHO, sem gastar o limite de uso da conversa.
- Botão "Importar personagem" (canto superior direito do quarto): abre o seletor de arquivos do Android (ACTION_OPEN_DOCUMENT, sem permissão extra), copia o .bbmodel para files/chars/ (pasta privada do app) e recria a tela (recreate()). Botão "Apagar este" apaga o personagem IMPORTADO que está sendo controlado (os de fábrica, Homem e Fernanda, não apagam).
- Lista dinâmica: Player.ALL / NAMES / FILES; Player.setRoster(); a troca (botão "Personagem") percorre todos. Nome = nome do arquivo. Posições iniciais em grade (20 unidades) a partir do spawn.
- Cada importado é escalado AUTOMATICAMENTE para ~22 unidades de altura e apoiado no chão (CharRender targetHeight). Se tiver animação (keyframes) toca a primeira animação ("cena_completa" se existir); senão usa o balanço procedural, que depende dos nomes Braco_D/Braco_E/Perna_D/Perna_E. Aviso (Toast) se passar de 80 mil triângulos. Arquivo inválido: aviso e é apagado.
- DESEMPENHO: só desenha os personagens a menos de 45 unidades do controlado (os outros ficam "escondidos" longe, mas existem).
- CONTEÚDO: BbScene ignora qualquer grupo cujo nome contenha anatomia/vulva/genital/penis (jogo IMPLÍCITO). Isso vale para importados também. Não reativar.
- Pendente: tocar animação POR NOME (idle/andar/correr/pular) quando os modelos tiverem; pular não passa por cima de móveis; joystick desenhado; sombras com alfa; janela dinâmica.

## Atualização 35 (v3.10) — CORREÇÕES DO FEEDBACK DO GILBERTO
Feedback (v3.9): (1) importar certos arquivos deixava a TELA PRETA e o app só abria depois de forçar parada, com o modelo importado ainda lá; (2) "Apagar este" não funcionava (4 personagens no mapa); (3) queria ZOOM; (4) queria testar as ANIMAÇÕES da Fernanda (peitos balançando); (5) queria importar GLB/GLTF/USDZ (tentou um machado em outro formato = tela preta); (6) o filtro de nomes de anatomia é "inútil" e pode quebrar algo.
- IMPORTAR sem recriar a tela: antes usava recreate() (pico de memória/tela preta). Agora o arquivo é copiado e a lista é recarregada NA PRÓPRIA tela (SceneRenderer.rebuild() via glView.queueEvent), com cache dos que já estavam carregados e liberação da GPU dos removidos (CharRender.release()). Valida: só .bbmodel (outras extensões: aviso "formato ainda nao suportado" SEM copiar), tamanho <= 60 MB, e o arquivo precisa começar com "{".
- PROTEÇÃO CONTRA TRAVAMENTO: antes de carregar um importado grava chars/.loading com o nome; ao terminar apaga. Se o app morrer/for fechado à força no meio, na próxima abertura o arquivo culpado é REMOVIDO e aparece um aviso. Qualquer erro (inclusive memória) ao abrir um importado: aviso e remoção do arquivo.
- APAGAR: botão "Apagar importados" abre uma LISTA (apagar um por um ou TODOS).
- ZOOM: pinça com dois dedos na metade direita (sem joystick) e botões "Zoom -/+". 3ª pessoa muda a distância (6..170); 1ª pessoa e câmera livre mudam o FOV (12..85). NEAR passou de 5 para 2.
- ANIMAÇÕES: BbScene guarda TODAS as animações do arquivo (animNames, selectAnimation). Botão "Animacao: auto/<nome>" cicla as animações do personagem controlado e toca a escolhida em loop (para inspecionar). No modo AUTO escolhe por NOME: parado = "idle"/"parado"; andando = "andar"/"walk"; correndo (joystick no fim) = "correr"/"run"; no ar = "pular"/"jump"; sem idle, usa o instante da andada com pernas mais retas. A Fernanda tem só "walk" (inclui os Seio_E/Seio_D balançando); use Animacao + Zoom para olhar de perto.
- FILTRO: o filtro genérico por palavras (anatomia/vulva/genital/penis) foi REMOVIDO do importador (era uma heurística fraca e podia esconder grupos legítimos). Permanece só a exclusão do grupo exato "Anatomia_vulva_adulta" na Fernanda de fábrica (o grupo não é necessário para testar a física dos seios).
- FORMATOS NOVOS (pendente): GLB/GLTF com malhas e texturas embutidas é viável (leitor próprio; animação por nós = sim, por ossos/skin = difícil). USDZ NÃO é viável no aparelho (formato USD binário): converter para GLB no computador (Blender) antes. Importar GLB como PERSONAGEM só faz sentido com ossos; para objetos (machado) criar um modo "objetos/props".

## Atualização 36 (v3.11) — CORREÇÕES (feedback da v3.10)
Feedback: jogo demora para entrar; animação do v17 "bugada"; ao minimizar os personagens ficam INVISÍVEIS; importar a Fernanda v17 (10 MB) = tela preta e o app fecha (ao reabrir o modelo está carregado).
- CAUSA do crash ao importar: o rebuild rodava por glView.queueEvent(), que o GLSurfaceView executa MESMO sem contexto de GPU (o app acabou de voltar do seletor de arquivos) -> chamadas GL sem contexto -> queda. CORREÇÃO: nenhum trabalho de GPU fora do onDrawFrame. requestRebuild() só levanta uma flag; stepLoad() (no onDrawFrame) faz o resto.
- CAUSA dos personagens invisíveis ao minimizar: ao voltar, a GPU perde texturas/buffers e o cache reaproveitava os IDs mortos. CORREÇÃO: glView.setPreserveEGLContextOnPause(true) (mantém o contexto) e, por segurança, o cache é limpo em onSurfaceCreated (recarrega tudo se o contexto foi mesmo perdido).
- DEMORA PARA ENTRAR: o quarto abre primeiro; os personagens entram UM POR QUADRO (fila wanted/stepLoad), com aviso "Carregando X...". android:largeHeap="true" no manifest (modelos de ~10 MB estouravam o heap).
- ANIMAÇÃO: (1) agora considera a ROTAÇÃO BASE dos grupos do Blockbench (Group.gx/gy/gz, hasBase) somada à da animação (antes era ignorada); (2) novo botão "Eixos" cicla 4 convenções de rotação (padrão ZYX com sinais -,-,+ / sinais + / ordem XYZ / XYZ com sinais +) para o Gilberto achar a certa SEM nova build. Pedir a ele qual preset ficou certo e fixar como padrão. Não suportado ainda: interpolação bezier (cai em linear), expressões Molang, data_points[1] (pre/post).
- Pendente: GLB/GLTF (props estáticos primeiro), joystick desenhado, janela dinâmica, sombras com alfa.

## Atualização 37 (v3.12) — CONVENÇÃO DE EIXOS DEFINIDA
- Teste do Gilberto no aparelho com o botão "Eixos": "padrao" (sinais -,-,+, ordem ZYX) = BUGADO; "sinais +" = CERTO; "ordem XYZ" (sinais -,-,+) = BUGADO; "XYZ + sinais +" = CERTO. Conclusão: o problema eram os SINAIS; a ordem não importou nos testes (ZYX mantida, que é a do Blockbench).
- Novo padrão: ROT_SIGN = {1,1,1} e POS_SIGN = {1,1,1} (a posição X passou a ser tratada igual, sem espelhar; NÃO testada separadamente), preset inicial = 1 ("sinais +"). O botão "Eixos" continua para novos testes. O quarto (animações da cena) também passa a usar esses sinais.

## Atualização 38 (v3.13) — NOVA FERNANDA (adult_base_woman_rig_cabelo_v11): CAMADAS, MOLA NO CABELO
- Modelo v11: 13,4 MB, 63 mil triângulos, 96 meshes, 112 grupos (rig completo: cintura, abdomen, tronco_superior, peito_D/E, pescoço, cabeça, rosto com mandibula/lingua/palpebras/olhos..., cabelo em mechas franja_/lateral_/tras_ , braços com dedos de 3 juntas, pernas com pé/dedos), 2 texturas 2048 (pele_rosto_limpo.jpg, paleta_rosto.png). Só 2 animações: "piscar" (4 s, palpebras) e "balanco" (2 s, cintura/peito/quadril, movimentos pequenos). Nomes dos grupos em minúsculas (braco_D...).
- O grupo "Onde eles está" (2 peças) era só referência para posicionar a textura dos mamilos (feita por outra conta): agora é IGNORADO pelo app.
- NOVO: ANIMAÇÕES EM CAMADA. Animações cujo nome contém piscar/blink/balanco/respir/breath/overlay/camada (ou começa com "layer") tocam SEMPRE por cima da principal (BbScene.isOverlayName, Group.orot/opos/oscl, relógio BbScene.overlayClock = Player.clock). Elas NÃO entram na escolha automática da animação principal. Se o modelo só tem camadas (caso da v11), o corpo usa o balanço procedural do código (braços descem 80°, braços/pernas balançam ao andar; nomes comparados sem diferenciar maiúsculas) e as camadas tocam por cima.
- NOVO: FÍSICA DE MOLA no cabelo: grupos cujo nome começa com franja_, lateral_, tras_ ou mola_ viram molas (atraso em relação à velocidade do personagem, overshoot, k = 90..150, amortecimento 9, ângulo máx 30°). Player agora guarda vx/vz.
- 1ª pessoa: esconde TODA a subárvore da cabeça (antes só o grupo "cabeca", e o cabelo/rosto ficavam aparecendo).
- PROBLEMA DO CORTE NO CORPO (relatado pelo Gilberto): o corpo é feito de peças rígidas separadas com BORDAS ABERTAS (análise da malha): tronco_superior tem uma borda aberta de 357 vértices (y 2,4..5,7; ombros/pescoço), abdomen tem bordas nos quadris e no topo, braço/perna/quadril têm bordas nas pontas e há um furo pequeno no esterno (x≈0, y 2,5..2,8). Ao girar os membros as aberturas mostram o interior. NÃO dá para consertar no app; conserto no Blockbench: sobrepor as peças nas juntas (estender o braço para dentro do tronco, cobrir ombro/quadril com "tampas" arredondadas da mesma textura), fechar o furo do esterno e dar margem (padding) nas ilhas de UV da textura (as emendas serrilhadas parecem borda de ilha sem sangramento).
