@echo off
chcp 65001 >nul
setlocal enabledelayedexpansion
echo ==========================================
echo Iniciando processo de commit e push...
echo ==========================================

REM ==========================================
REM 1) Lista as ultimas 8 tags alcancaveis
REM    pelo branch atual (antes de qualquer coisa)
REM ==========================================
echo.
echo ULTIMAS 8 TAGS ALCANCAVEIS PELO BRANCH ATUAL:
echo ==========================================

set "temp_tags=%temp%\tags_%random%.txt"
git for-each-ref --merged HEAD --sort=-v:refname --count=8 --format="%%(refname:short)|%%(subject)|%%(creatordate:short)" refs/tags > "%temp_tags%"

if not exist "%temp_tags%" (
    echo Nenhuma tag encontrada.
    goto :apos_listar_tags_inicial
)

set idx=0
for /f "usebackq tokens=1,2,3 delims=|" %%a in ("%temp_tags%") do (
    set "linha_!idx!=%%a - %%b (%%c)"
    set /a idx+=1
)

if !idx! EQU 0 (
    echo Nenhuma tag alcancavel pelo branch atual.
    del "%temp_tags%" >nul 2>&1
    goto :apos_listar_tags_inicial
)

set /a idx-=1
for /l %%i in (!idx!,-1,0) do (
    echo !linha_%%i!
)

del "%temp_tags%" >nul 2>&1

:apos_listar_tags_inicial
echo.
echo ==========================================
echo.

REM ==========================================
REM 2) Verifica se ha alteracoes na working tree
REM ==========================================
git status --porcelain | findstr . >nul
if errorlevel 1 (
    echo NENHUMA ALTERACAO NA WORKING TREE.
    echo Nenhuma tag nova sera criada.
    echo.

    for /f "delims=" %%b in ('git rev-parse --abbrev-ref HEAD') do set "branch_atual=%%b"

    REM Garante que o ref remoto do branch existe localmente
    git rev-parse --verify "origin/!branch_atual!" >nul 2>&1
    if errorlevel 1 (
        echo AVISO: origin/!branch_atual! nao existe localmente.
        echo Rode: git fetch origin
        echo.
        echo Aguardando 10 segundos para fechar...
        timeout /t 10 /nobreak >nul
        goto :eof
    )

    REM Conta commits locais a frente do remoto
    set "commits_pendentes=0"
    for /f "delims=" %%c in ('git rev-list --count origin/!branch_atual!..HEAD 2^>nul') do set "commits_pendentes=%%c"

    if "!commits_pendentes!"=="0" (
        echo Nenhum commit pendente de envio no branch !branch_atual!.
        echo.
        echo Aguardando 10 segundos para fechar...
        timeout /t 10 /nobreak >nul
        goto :eof
    )

    echo Commits locais ainda nao enviados ^(!commits_pendentes!^):
    git log origin/!branch_atual!..HEAD --oneline
    echo.
    set /p enviar="Enviar commits pendentes do branch !branch_atual! (S/N)? [N]: "
    if /i "!enviar!"=="S" (
        git push origin !branch_atual!
        if errorlevel 1 (
            echo.
            echo ==========================================
            echo ERRO: falha no push do branch !branch_atual!.
            echo ==========================================
            pause
            goto :eof
        )
    )
    echo.
    echo Aguardando 10 segundos para fechar...
    timeout /t 10 /nobreak >nul
    goto :eof
)

echo.
echo ALTERACOES ENCONTRADAS:
git status
echo.

:loop_arquivos
set "arquivos="
set /p "arquivos=Quais arquivos deseja incluir ( . )? "
if not defined arquivos goto :sem_arquivos
if "!arquivos!"=="" goto :sem_arquivos
REM Rejeita entrada so com espacos
set "arq_teste=!arquivos: =!"
if "!arq_teste!"=="" goto :sem_arquivos
goto :add_arquivos

:sem_arquivos
echo.
echo Nao foram selecionados arquivos.
echo Digite "." para incluir tudo, ou informe um ou mais arquivos.
echo.
goto :loop_arquivos

:add_arquivos
echo Adicionando: !arquivos!
git add !arquivos!
if errorlevel 1 (
    echo.
    echo ==========================================
    echo ERRO: falha no git add !arquivos!
    echo ==========================================
    pause
    goto :fim
)

echo.
echo ==========================================
echo.

REM Pega a ultima tag ALCANCAVEL pelo branch atual
set "ultima_tag="
for /f "delims=" %%i in ('git tag --merged HEAD --sort=v:refname') do (
    set "ultima_tag=%%i"
)

if not defined ultima_tag (
    echo Nenhuma tag encontrada no branch atual. Usando versao inicial v0.0.01
    set "sugestao_tag=v0.0.01"
    set "tagv=!sugestao_tag!"
    goto :pular_validacao
)

REM Remove o "v" do inicio
set "sem_v=%ultima_tag:~1%"

REM Separa por pontos
for /f "tokens=1,2,3 delims=." %%a in ("!sem_v!") do (
    set "major=%%a"
    set "minor=%%b"
    set "patch_full=%%c"
)

REM ---- Detecta formato do patch na ultima tag ----
REM patch_full pode ser "59", "001", "018a", "18a", etc.
set "ultimo_caractere=!patch_full:~-1!"
set "tem_letra=0"
for %%L in (a b c d e f g h i j k l m n o p q r s t u v w x y z) do (
    if /i "!ultimo_caractere!"=="%%L" set "tem_letra=1"
)

set "patch_num_base=!patch_full!"
if !tem_letra!==1 set "patch_num_base=!patch_full:~0,-1!"

REM Conta a largura do patch numerico (ex.: "59" -> 2, "001" -> 3)
set "patch_largura=0"
set "tmp=!patch_num_base!"
:conta_largura
if not "!tmp!"=="" (
    set "tmp=!tmp:~1!"
    set /a patch_largura+=1
    goto :conta_largura
)

if !tem_letra!==1 (
    REM Tem letra: mantem o mesmo numero e incrementa apenas a letra
    set "patch_num=!patch_num_base!"
    set "letra=!ultimo_caractere!"

    if /i "!letra!"=="z" (
        REM Se for 'z', vai para o proximo numero com 'a'
        for /f "tokens=* delims=0" %%n in ("!patch_num!") do set "patch_clean=%%n"
        if "!patch_clean!"=="" set "patch_clean=0"

        set /a patch_clean+=1

        REM Formata patch com a largura detectada
        set "patch_formatado=!patch_clean!"
        :pad_patch_z
        set "tmp_len=0"
        set "tmp=!patch_formatado!"
        :conta_z
        if not "!tmp!"=="" (
            set "tmp=!tmp:~1!"
            set /a tmp_len+=1
            goto :conta_z
        )
        if !tmp_len! LSS !patch_largura! (
            set "patch_formatado=0!patch_formatado!"
            goto :pad_patch_z
        )

        set "sugestao_tag=v%major%.%minor%.!patch_formatado!a"
    ) else (
        REM Nao e 'z': mantem o numero e incrementa a letra
        set "ascii=0"
        for /f "delims=" %%L in ('powershell -command "[int][char]'!letra!'"') do set "ascii=%%L"
        set /a ascii+=1
        for /f "delims=" %%C in ('powershell -command "[char]!ascii!"') do set "proxima_letra=%%C"

        REM Mantem o mesmo numero (ja preserva zeros a esquerda)
        set "patch_formatado=!patch_num!"

        set "sugestao_tag=v%major%.%minor%.!patch_formatado!!proxima_letra!"
    )
) else (
    REM Nao tem letra: apenas incrementa o numero
    set "patch_num=!patch_full!"

    for /f "tokens=* delims=0" %%n in ("!patch_num!") do set "patch_clean=%%n"
    if "!patch_clean!"=="" set "patch_clean=0"

    set /a patch_clean+=1

    REM Formata patch com a largura detectada (2 -> 60, 3 -> 002)
    set "patch_formatado=!patch_clean!"
    :pad_patch_num
    set "tmp_len=0"
    set "tmp=!patch_formatado!"
    :conta_num
    if not "!tmp!"=="" (
        set "tmp=!tmp:~1!"
        set /a tmp_len+=1
        goto :conta_num
    )
    if !tmp_len! LSS !patch_largura! (
        set "patch_formatado=0!patch_formatado!"
        goto :pad_patch_num
    )

    set "sugestao_tag=v%major%.%minor%.!patch_formatado!"
)

set "tagv=!sugestao_tag!"
goto :loop_mensagem

:pular_validacao
echo Usando tag inicial: !tagv!
echo.

:loop_mensagem
set "mensagem="
echo Tag da nova versao: !sugestao_tag!
echo Digite a mensagem do commit, ou "-" para alterar a tag:
set /p "mensagem=> "
if not defined mensagem (
    echo ERRO: Mensagem nao pode estar vazia!
    goto loop_mensagem
)
if "!mensagem!"=="-" goto :alterar_tag
set "msg_teste=!mensagem: =!"
if "!msg_teste!"=="" (
    echo ERRO: Mensagem nao pode conter apenas espacos!
    goto loop_mensagem
)
goto :apos_mensagem

:alterar_tag
set "tagv="
echo Nova tag (%sugestao_tag%):
set /p "tagv=> "
if not defined tagv set "tagv=%sugestao_tag%"
set "sugestao_tag=!tagv!"
goto :loop_mensagem

:apos_mensagem
echo.
echo ==========================================
echo(Commit: !mensagem!
echo(Tag   : !tagv!
echo ==========================================
echo.

if not defined mensagem (
    echo ERRO: mensagem vazia. Abortando.
    pause
    goto :fim
)
if "!mensagem!"=="" (
    echo ERRO: mensagem vazia. Abortando.
    pause
    goto :fim
)

REM ---- Pre-valida a tag no remoto ANTES de commitar/taggear ----
set "tag_existe_remoto=0"
set "hash_remoto="
for /f "delims=" %%r in ('git ls-remote --tags origin "refs/tags/!tagv!" 2^>nul') do (
    set "tag_existe_remoto=1"
    for /f "tokens=1" %%h in ("%%r") do set "hash_remoto=%%h"
)

if !tag_existe_remoto!==1 (
    for /f "delims=" %%h in ('git rev-parse HEAD') do set "hash_local=%%h"
    if /i not "!hash_remoto!"=="!hash_local!" (
        echo.
        echo ==========================================
        echo ERRO: A tag !tagv! JA EXISTE no servidor
        echo       apontando para OUTRO commit:
        echo       remoto: !hash_remoto!
        echo       local : !hash_local!
        echo.
        echo Nada foi commitado. Escolha outra tag ou
        echo resolva manualmente. (Sem --force, por design.)
        echo ==========================================
        pause
        goto :fim
    )
)

git commit -m "!mensagem!"
if errorlevel 1 (
    echo.
    echo ==========================================
    echo ERRO: falha no git commit!
    echo ==========================================
    pause
    goto :fim
)

git rev-parse -q --verify "refs/tags/!tagv!" >nul 2>&1
if errorlevel 1 goto :criar_tag
echo Tag !tagv! ja existe localmente. Pulando criacao.
goto :apos_criar_tag

:criar_tag
git tag !tagv!
if errorlevel 1 goto :tag_erro
echo Tag !tagv! criada localmente.
goto :apos_criar_tag

:tag_erro
echo.
echo ==========================================
echo ERRO: falha ao criar a tag local !tagv!
echo Ela pode ja existir localmente.
echo Use: git tag -d !tagv!  (se quiser recriar)
echo ==========================================
pause
goto :fim

:apos_criar_tag

:pergunta_push
echo.
set /p enviar="Enviar para o servidor (S/N)? [S]: "
if "!enviar!"=="" set enviar=S
if /i "!enviar!"=="S" goto :push
if /i "!enviar!"=="N" goto :fim_sem_push
echo Opcao invalida! Use S ou N.
goto :pergunta_push

:push
echo.
echo ENVIANDO PARA O SERVIDOR...

for /f "delims=" %%b in ('git rev-parse --abbrev-ref HEAD') do set "branch_atual=%%b"
for /f "delims=" %%h in ('git rev-parse HEAD') do set "hash_local=%%h"

echo.
echo [1/2] git push origin !branch_atual!
git push origin !branch_atual!
if errorlevel 1 (
    echo.
    echo ==========================================
    echo ERRO: Falha ao enviar o branch !branch_atual!.
    echo Veja a mensagem do git acima.
    echo ==========================================
    pause
    goto :fim
)

echo.
echo [2/2] git push origin refs/tags/!tagv!
git push origin refs/tags/!tagv!
if errorlevel 1 (
    echo.
    echo ==========================================
    echo ERRO: Falha ao enviar a tag !tagv!.
    echo A tag pode ja existir no servidor com outro
    echo conteudo. Resolva manualmente (sem --force).
    echo ==========================================
    pause
    goto :fim
)

REM ---- Verificacao pos-push: confirma que a tag chegou ----
set "tag_ok=0"
for /f "tokens=1" %%h in ('git ls-remote --tags origin "refs/tags/!tagv!"') do (
    if /i "%%h"=="!hash_local!" set "tag_ok=1"
)

if !tag_ok!==0 (
    echo.
    echo ==========================================
    echo ERRO DE VERIFICACAO: a tag !tagv! nao foi
    echo encontrada no servidor apontando para
    echo !hash_local! apos o push.
    echo ==========================================
    pause
    goto :fim
)

echo ==========================================
echo Commit/push concluido! Tag: !tagv!
echo ==========================================
goto :eof

:fim_sem_push
echo.
echo ==========================================
echo Commit e tag criados localmente. Push cancelado.
echo ==========================================
goto :eof

:fim
goto :eof