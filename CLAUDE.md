# Vesti

Апликација и веб за српске, светске и науку/tech вести, минималистички, као класичне новине.
Репо: `ludwize/kravos-vesti` (јаван). Пакет: `net.kravos.vesti`. Грана: `main`.

## Правила рада
- Разговарај на српском, ћирилицом, екавицом, кратко и опуштено. Језик интерфејса задржи какав је у апликацији.
- Модел: ради на Sonnet-у. Планирање и тражење багова ради на Opus-у (subagent са `model: opus`). Ако не може, затражи да се модел пребаци.
- Репо је јаван: у фајлове, commit поруке и логове не уписуј ништа лично, ни кључеве ни лозинке.
- Ако се ово разликује од кода, важи код; јави разлику и исправи овај фајл.
- Пре испоруке провери build и екране на емулатору, па реци шта је проверено, а шта није.

## Одлуке о апликацији
- RSS и live блогови, груписање прича, читач, сачувано за касније (синхронизација преко приватног Gist-а).
- Од српских портала фокус на N1 и Danas.

## Структура (`app/src/main/java/net/kravos/vesti/`)
- `data/` извори (`Sources`, `Categories`), `Rss`, `Cluster`, `Extract`, `Social`, `Fun`, `GistSync`
- `ui/screens/` фид, прича, читач

## Build и издања
- Kotlin / Compose, minSdk 26, compileSdk и targetSdk 35. Build ради GitHub Actions (`.github/workflows/build.yml`); облачно окружење без приступа Google Maven-у не може да гради Android.
- **Сваки push на `main` прави ново издање** (release `build-N`, верзија `1.0.N`) које апликација сама нуди за ажурирање. За измене без издања користи `[skip ci]`.
- Потписивање: `signing/release.jks.enc` + secret `KP_SIGNING_PASS`. Не комитуј откључан keystore и не мењај кључ, јер ажурирање престаје да ради.
- Самоажурирање: `update/Updater.kt` чита `releases/latest`, па репо мора да остане јаван.
- APK се објављује и на грану `ci-logs/apk`.
- Веб: `web/build.py` чита `Sources.kt` и `Categories.kt` и прати логику из `Cluster.kt`; `web.yml` се сам покреће отприлике на 10 минута. Адреса vesti.kravos.net. `keepalive.yml` једном месечно комитује на `main`.

## Тестирање
- Unit тестови (`testReleaseUnitTest`) иду уз build.
- Smoke тест на емулатору (`.github/scripts/smoke.sh`): отвара екране, снима их и хвата падове. Резултати иду на грану `ci-logs/smoke`; погледај слике.
- Лог неуспелог build-а: грана `ci-logs/build`.

## Пази
- Измена `Sources.kt`, `Categories.kt` или груписања тиче се и веба.
