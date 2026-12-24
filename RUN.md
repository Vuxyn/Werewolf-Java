# Compile, Test & Run - Werewolf: Hollow Night

Jalankan perintah berikut dari folder root repository.

## Build & Test dengan Maven (Direkomendasikan)

```bash
# Menjalankan kompilasi dan seluruh unit/integration test JUnit 5
mvn test

# Membuat paket JAR aplikasi
mvn package
```

## Compile Manual (Plain JDK 11+ / JDK 21)

**Windows (PowerShell):**

```powershell
New-Item -ItemType Directory -Force -Path bin | Out-Null
$files = Get-ChildItem -Path src -Recurse -Filter *.java | ForEach-Object { $_.FullName }
javac -encoding UTF-8 -cp "lib/*" -d bin $files
```

**Windows (CMD):**

```cmd
if not exist bin mkdir bin
dir /s /b src\*.java > sources.txt
javac -encoding UTF-8 -cp "lib/*" -d bin @sources.txt
del sources.txt
```

**Linux / macOS:**

```bash
mkdir -p bin
javac -encoding UTF-8 -cp "lib/*" -d bin $(find src -name "*.java")
```

## Run

### Client / GUI (`Main`)

**Windows (PowerShell / CMD):**

```powershell
java -cp "bin;lib/*;resources" Main
```

**Linux / macOS:**

```bash
java -cp "bin:lib/*:resources" Main
```

### Dedicated Server (`ServerMain`)

**Windows (PowerShell / CMD):**

```powershell
java -cp "bin;lib/*;resources" ServerMain
```

**Linux / macOS:**

```bash
java -cp "bin:lib/*:resources" ServerMain
```

Tambahkan argumen port di akhir perintah jika ingin menggunakan port selain default `5000` (contoh: `ServerMain 5000`).

## Opsi Konfigurasi Runtime (Opsional)

Salin `resources/config.properties.example` ke `resources/config.properties` (dan `resources/db.properties.example` ke `resources/db.properties`), atau gunakan properti JVM berikut:

```bash
# Path konfigurasi eksternal
java -Dwerewolf.config=/path/config.properties -Dwerewolf.db.config=/path/db.properties -cp "bin:lib/*:resources" ServerMain 5000

# Mengaktifkan TLS socket dan file log terstruktur
java -Dwerewolf.network.tls.enabled=true -Dwerewolf.log.file=server.log -cp "bin:lib/*:resources" ServerMain 5000
```
