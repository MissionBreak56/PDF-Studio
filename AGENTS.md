# PDF Studio: instruções para agentes de desenvolvimento

Aplicativo Android nativo desenvolvido em Kotlin e Jetpack Compose. A raiz deste repositório contém o projeto Gradle; o módulo Android é `app/`.

- Nome do aplicativo: PDF Studio
- Application ID: `com.pdfstudio.app`
- Namespace Kotlin: `com.pdfstudio.app`
- Versão atual: `3.0.2`
- Interface fixa em português brasileiro e modo escuro.

## Compilar e testar

- Compilar Kotlin: `./gradlew :app:compileReleaseKotlin`
- Gerar APK de depuração: `./gradlew :app:assembleDebug`
- Testes unitários: `./gradlew :app:testReleaseUnitTest`
- Testes instrumentados: `./gradlew :app:connectedDebugAndroidTest -PsideBySide`

Use `-PsideBySide` nos testes instrumentados para instalar a versão de teste separadamente e preservar os dados do aplicativo principal. Sempre verifique o comportamento em um dispositivo Android conectado.

## Organização do código

- `Theme.kt`, `Kit.kt`: paleta, tipografia e componentes compartilhados.
- `Tools.kt`, `Pdf.kt`, `PdfRender.kt`: catálogo e processamento de ferramentas PDF.
- `ToolScreen.kt`, `PageEditors.kt`: telas de ferramentas e edição de páginas.
- `Scanner.kt`, `Review.kt`, `ScanModel.kt`, `DocCamera.kt`, `DocVision.kt`: scanner e processamento de imagens.
- `Viewer.kt`, `DocxViewer.kt`: visualizadores de PDF e DOCX.
- `Storage.kt`, `Files.kt`, `PhoneFiles.kt`: armazenamento e gerenciamento de arquivos.
- `app/src/test/`: testes unitários.
- `app/src/androidTest/`: testes instrumentados.

## Convenções

- Faça alterações pequenas e focadas, preservando o estilo existente.
- Use componentes e cores do tema em vez de introduzir estilos isolados.
- Preserve os arquivos do usuário e não altere a chave de assinatura.
- O endereço oficial do repositório é `https://github.com/MissionBreak56/PDF-Studio`.
- Não envie alterações para outros repositórios remotos.
- Escreva sempre os títulos e as descrições das releases em português brasileiro.
