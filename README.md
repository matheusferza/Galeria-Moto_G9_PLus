# Memory Gallery

Galeria Android de fotos e vídeos, offline, com interface em português e foco no Motorola Moto G9 Plus. A navegação se inspira na organização da One UI e usa identidade visual própria.

## Download

Baixe o APK assinado na [página de Releases](https://github.com/matheusferza/Galeria-Moto_G9_PLus/releases).

Para instalar, abra o APK no celular e autorize a instalação pela fonte utilizada. O Android pode solicitar acesso às fotos e aos vídeos ao abrir a galeria.

## Recursos

- Grade de imagens e vídeos agrupada por data, com ajuste de colunas por pinça.
- Álbuns do armazenamento interno e do cartão SD, criação de pastas, cópia e movimentação.
- Visualizador com navegação entre mídias, zoom e detalhes.
- Reprodução de vídeos com progresso, mudo e rotação.
- Seleção múltipla, compartilhamento, favoritos e Lixeira com restauração.
- Busca por nome, data e álbum.
- Edição de imagens com corte, rotação, brilho e contraste, salvando uma cópia.
- Tema claro, escuro ou conforme o sistema.

Sugestões, Localizações e Álbuns compartilhados aparecem no menu como opções ainda não disponíveis.

## Privacidade e permissões

O aplicativo funciona offline, sem anúncios, rastreamento ou permissão de internet. O acesso às mídias usa o MediaStore. No Android 11, operações sobre arquivos de outros aplicativos podem exigir confirmação do sistema. A seleção múltipla permite agrupar a operação.

No Android 12 ou superior, **Configurações → Gerenciamento de mídias** abre o acesso especial do sistema. Quando concedido, ele permite ao Android dispensar confirmações próprias ao mover mídias para a Lixeira ou excluí-las. A confirmação da galeria continua disponível. O acesso pode ser revogado nas configurações do Android.

## Tecnologias

Kotlin, Jetpack Compose, Material 3, MVVM, MediaStore, Coil, Media3, Room e Paging 3. Compatível com Android 10 ou superior.

## Compilar no Windows

Instale o JDK 17 e o Android SDK com a plataforma 36. Abra a pasta do projeto no Android Studio ou configure o SDK em `local.properties`.

```powershell
.\gradlew.bat :app:assembleDebug
```

O APK de depuração fica em `app/build/outputs/apk/debug/app-debug.apk`.

Para uma distribuição assinada, configure as credenciais de assinatura locais conforme `app/build.gradle.kts` e execute

```powershell
.\gradlew.bat :app:assembleRelease
```

O APK fica em `app/build/outputs/apk/release/app-release.apk`. Guarde a chave de assinatura em local seguro. Credenciais e APKs não são versionados.

## Estrutura

- `app/src/main/java/br/com/memorygallery/ui` — telas e componentes Compose.
- `app/src/main/java/br/com/memorygallery/media` — acesso e operações sobre mídias.
- `app/src/main/java/br/com/memorygallery/data` — persistência de favoritos.
- `app/src/main/java/br/com/memorygallery/viewmodel` — estado e paginação.
- `design` — imagem original do ícone.
- `tools` — script para gerar os ícones do launcher.
