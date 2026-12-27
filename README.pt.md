# Radar REDEMET

[Read in English](README.md)

![Radar REDEMET](assets/radar-redemet-banner.png)

Aplicativo leve para Android TV que exibe imagens de radar MAXCAPPI do REDEMET
sobre um mapa OpenStreetMap. O projeto foi feito para uma TV com pouca memória:
o Leaflet é local, as respostas ficam em cache por três horas e não existe
serviço em segundo plano nem consulta contínua à rede.

## Configuração

Copie `app/src/main/assets/config.example.json` para
`app/src/main/assets/config.json`. O arquivo `config.json` é ignorado pelo Git
e deve conter a chave usada no desenvolvimento.

Os campos principais são `api_endpoint`, `api_key`, `area`, `animation`,
`default_view`, `cities`, `start_city`, `start_city_label`, `target_radar` e
`target_radar_label`. Cada cidade precisa de `id`, `name`, `lat` e `lon`.
`start_city` deve ser igual ao `id` de uma cidade. O radar usado no modo limpo
é escolhido por `target_radar` e seu nome exibido vem de `target_radar_label`.
`default_view` define latitude, longitude e zoom usados quando a cidade inicial
não está ativa.

Exemplo:

```json
"cities": [
  {"id": "sao_paulo", "name": "São Paulo", "lat": -23.5505, "lon": -46.6333},
  {"id": "brasilia", "name": "Brasília", "lat": -15.7939, "lon": -47.8828},
  {"id": "rio", "name": "Rio de Janeiro", "lat": -22.9068, "lon": -43.1729}
]
```

A chave da API é lida da configuração durante a compilação. Não coloque uma
chave real em arquivos rastreados ou na documentação.

Para criar uma API Key e acessar os serviços do REDEMET, siga a documentação
oficial do DECEA em [API REDEMET: o que é](https://ajuda.decea.mil.br/artigos/api-redemet-o-que-e).
Cada usuário deve criar e utilizar sua própria chave conforme as instruções
apresentadas nessa documentação.

## Botões e controle remoto

Da esquerda para a direita, a barra possui:

1. `Auto`: alterna entre desligado, 1, 5, 10 e 30 minutos.
2. `−`: reduz o zoom.
3. `+`: aumenta o zoom.
4. `Legenda`: mostra ou esconde a lista de radares.
5. `Mapa`: ativa ou desativa a navegação pelo mapa.
6. `Início`: centraliza na cidade configurada ou volta para o Brasil.
7. `↻`: força uma atualização imediata.

No modo normal, Left e Right movimentam o foco entre os botões e OK executa o
botão selecionado. Com `Mapa: ativo`, as setas movimentam o mapa e OK retorna
ao menu. O zoom também pode ser alterado diretamente pelos botões visíveis `−`
e `+`.

## Capturas de tela

A barra com os controles configurados:

![Controles do Radar REDEMET](assets/screenshots/radar-controls.png)

O modo limpo, exibindo somente a atualização do radar-alvo configurado:

![Modo limpo do Radar REDEMET](assets/screenshots/radar-clean-mode.png)

## Parametrização do botão Menu

O botão físico de três linhas pode ser configurado no `config.json`:

```json
"menu_keycode": 82,
"menu_action": "toggle_clean_mode"
```

O código `82` corresponde ao Android `KEYCODE_MENU`, usado pelo controle da
TCL. Com `toggle_clean_mode`, o botão alterna o modo limpo: esconde a barra e a
legenda e deixa somente a informação da última atualização do radar-alvo. Essa
preferência é salva e continua valendo depois de fechar e abrir o aplicativo.

Para deixar o botão sem ação, use `"menu_action": "none"`. Se outro controle
enviar um código diferente, altere `menu_keycode`. O código pode ser
identificado na TV com `getevent -lt`.

## Cache e atualização

Na primeira abertura, o app consulta a API. Nas aberturas seguintes, usa o
cache até completar três horas; depois disso, tenta uma nova consulta. Um novo
boot do Android também provoca uma nova tentativa. O botão `↻` sempre força a
consulta. A atualização automática começa desligada e é ajustada pelo botão
`Auto`.

Os horários recebidos em UTC são convertidos para BRT (GMT-3).

## Compilação e instalação

Na raiz do repositório:

```sh
tools/docker-build.sh
```

O APK é gerado em `app/build/outputs/apk/release/app-release.apk`, dentro do
projeto `redemet`. O identificador é `com.henriqueramos.redemet` e o nome no
launcher é `Radar REDEMET`.

## Créditos

O Leaflet é incluído localmente. O mapa usa tiles do OpenStreetMap e mantém a
atribuição exigida aos colaboradores do OpenStreetMap.
