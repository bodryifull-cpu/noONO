# 🛡 noONO — VPN-прототип (proof-of-concept)

Это код **только VPN-блокировщика** для приложения noONO — первой технической
рискованной части по плану MVP-1. Цель — собрать и проверить на устройстве,
что локальный VPN поднимается, DNS-фильтрация работает, чужой VPN не
ломает наш и foreground-уведомление держит сервис живым.

---

## 📁 Структура

```
app/src/main/
├── AndroidManifest.xml                          # INTERNET только для <service>
├── assets/
│   └── blacklist_adult.txt                      # bundled список, ~40 доменов
├── java/com/noono/app/
│   ├── NoonoApplication.kt                      # @HiltAndroidApp
│   ├── di/AppModule.kt                          # Hilt bindings (Room)
│   ├── data/
│   │   ├── consent/ConsentRepository.kt         # чекбокс самоконтроля
│   │   └── blocker/
│   │       ├── BlockerDatabase.kt               # Room (v1)
│   │       ├── BlockRuleEntity.kt               # EXACT / WILDCARD / ALLOW
│   │       ├── AccessAttemptEntity.kt           # лог попыток
│   │       └── BlockerDao.kt
│   ├── vpn/
│   │   ├── BlockerVpnService.kt                 # ядро: туннель + цикл чтения
│   │   ├── VpnController.kt                     # Hilt-фасад для UI
│   │   ├── VpnConfigurator.kt                   # собирает VpnService.Builder
│   │   ├── VpnConflictDetector.kt               # детект чужого VPN
│   │   ├── PacketProcessor.kt                   # разбор IP+UDP+DNS, решение
│   │   ├── UpstreamDnsForwarder.kt              # форвард на 1.1.1.1
│   │   ├── dns/
│   │   │   ├── DnsMessage.kt                    # модели header/question
│   │   │   └── DnsPacketCodec.kt                # парсер + сборка NXDOMAIN
│   │   ├── blacklist/
│   │   │   ├── DomainTrie.kt                    # wildcard-trie
│   │   │   ├── BlockerBlacklist.kt              # exact + wildcard + allow
│   │   │   └── BlacklistLoader.kt               # assets → rules
│   │   └── notification/
│   │       └── BlockerNotification.kt           # foreground-канал и нотификация
│   └── ui/
│       ├── MainActivity.kt                      # @AndroidEntryPoint
│       └── blocker/
│           ├── BlockerScreen.kt                 # Compose-экран
│           └── BlockerViewModel.kt
└── res/
    ├── drawable/ic_shield.xml                   # геральдический щит
    ├── values/{strings,colors,themes}.xml
    └── xml/data_extraction_rules.xml            # запрет backup в облако
```

---

## 🧪 Тесты

```bash
./gradlew :app:test
```

Покрытие:

- `DnsPacketCodecTest` — парсинг валидных/обрезанных/пустых пакетов, NXDOMAIN, format-error.
- `BlockerBlacklistTest` — exact, wildcard, whitelist priority, case-insensitivity, replace atomic.
- `DomainTrieTest` — wildcard глубина, точное совпадение.
- `PacketProcessorIntegrationTest` — собирает реалистичный IPv4+UDP+DNS-пакет для
  `*.pornhub.com`, прогоняет через `PacketProcessor.decide()`, проверяет что:
  - в `Decision.Block.responsePacket` IP-src/dst поменяны местами,
  - UDP-порта поменяны местами,
  - DNS ID сохранён,
  - DNS FLAGS = `0x8183` (QR|RD|RA|RCODE=NXDOMAIN).
  А также: `github.com` → `Decision.Forward`, TCP/UDP-443 → `Drop`,
  whitelist-домен в зоне wildcard-блокировки → `Forward` (allow выигрывает).

---

## 🛠 Ручная проверка на устройстве (чеклист QA)

1. **Установка**
   - Подключи Android-устройство с Android 8.0+.
   - `./gradlew :app:installDebug`.
   - Открой noONO → должен показаться экран «Дозор разума».

2. **Согласие на самоконтроль**
   - Тапни «Я устанавливаю на своё устройство для самоконтроля».
   - Согласие сохранится в DataStore.

3. **Поднять щит**
   - Тапни «Поднять щит».
   - Появится **системный диалог VpnService** («Запрос на подключение»).
   - Подтверди → статус сменится на «Дозор активен».

4. **Foreground-уведомление**
   - Потяни шторку уведомлений → должно быть «Дозор активен — твой щит на страже».
   - Если скрыть/смахнуть — через ~30 сек Android убьёт сервис. Это нормально,
     мы потом добавим «смахнуть → пауза 15 мин» через кнопку в уведомлении.

5. **Блокировка**
   - Открой Chrome → введи `pornhub.com` → должно быть «Не удаётся найти DNS-адрес».
   - Открой `github.com` → должен загрузиться (whitelist).
   - Открой `xvideos.com` (wildcard) → должно быть NXDOMAIN.

6. **Лог попыток**
   - В логах Logcat фильтруй по тегу `BlockerVpnService` — увидишь
     «Tunnel established: 10.10.10.2» и каждое срабатывание блокировки.

7. **Конфликт VPN**
   - Запусти другое VPN-приложение (AdGuard, NordVPN).
   - Вернись в noONO → тапни «Поднять щит» → система предложит отключить
     текущий VPN. Подтверди или отклони — наш сервис должен корректно
     стартовать/отказать.

8. **Отзыв**
   - Зайди в **Настройки → Сеть и Интернет → VPN** → нажми ⓘ рядом с noONO
     → «Отключить». Сервис должен остановиться, foreground-уведомление
     исчезнуть, статус на экране — «Дозор спит».

---

## ⚠️ Что НЕ реализовано в прототипе

> Актуально на текущий момент: полный форвард с пересборкой IP+UDP
> РЕАЛИЗОВАН (`Decision.Forward.buildResponse` + SERVFAIL при молчании
> upstream). DoH/DoT известных резолверов (Google, Cloudflare, Quad9,
> OpenDNS, AdGuard) душатся маршрутами в туннель — приложения откатываются
> на фильтруемый системный DNS.

- **Полный TCP-перехват** (tun2socks): без него DoH/DoT неизвестных
  резолверов и hardcoded-DNS приложений обходят фильтр. Отдельная
  большая задача.
- **Обновление блэклиста из сети**: РЕАЛИЗОВАНО (экран «Правила и
  попытки» → «Обновить список из сети», one-shot с подтверждением,
  только https + allowlist хостов, лимит размера, atomic replace).
- **Friction-пауза**: РЕАЛИЗОВАНА через friction-уведомление в момент
  блокировки («Дозор отбил атаку… пережди волну», троттлинг 2 мин) +
  временный обход домена на 10 минут из журнала попыток. Экран с дыханием
  в прозрачном таске поверх браузера — возможное усиление позже.
- **Hard Mode**: РЕАЛИЗОВАН как «Битва за щит» — 3 математических примера
  на отключение, победа = пауза 15 минут с автоподъёмом, тумблер в настройках.
- **Риск-окно**: РЕАЛИЗОВАНО — авто-подъём щита в опасные часы (будильник
  + fallback уведомление с автоподъёмом при открытии приложения),
  авто-опускание в конце, подбор окна по пику из аналитики.
- **SQLCipher**: в release-варианте подключить `net.zetetic:android-database-sqlcipher`,
  ключ из PIN через PBKDF2.
- **Обновление блэклиста из сети**: требует явного one-shot download с
  подтверждением. Сейчас — только bundled assets.
- **Биометрия для входа в приложение**: место подключения — `MainActivity.onCreate`.

---

## 🔒 Что гарантирует privacy-first

- `allowBackup="false"` + `data_extraction_rules.xml` запрещают любую передачу данных в облако или на новое устройство.
- `android:exported="false"` на VPN-сервисе — никто извне не может его bind-ить.
- Все пользовательские данные (дневник, срывы, ордена) — в зашифрованной локальной БД (после подключения SQLCipher).
- Чекбокс самоконтроля — без явного согласия VPN-сервис не стартует.
- Никаких аналитических SDK, никакого Crashlytics/Firebase.

### Про разрешение INTERNET (честно)

`INTERNET` объявлен **на уровне приложения**, а не per-component. Это сознательный
выбор, потому что Android **не поддерживает** per-component permissions для
системных разрешений вроде INTERNET — это ограничение платформы.

Без INTERNET `VpnService` не сможет форвардить разрешённые DNS-запросы на
upstream (1.1.1.1:53), и приложение станет бесполезным (все домены NXDOMAIN).

Это **стандартный подход** для всех VPN-блокировщиков на Android —
AdGuard, Blokada, RethinkDNS все объявляют INTERNET глобально.

Privacy-first гарантии в нашем случае обеспечиваются **кодом**, а не манифестом:
- Прямых HTTP/HTTPS-клиентов в коде нет (нет OkHttp/Retrofit, нет HTTP SDK).
- Единственное место, открывающее сокеты наружу — `UpstreamDnsForwarder` в `BlockerVpnService`.
- Никаких Crashlytics/Firebase/Amplitude SDK.
- Все пользовательские данные — локально, в Room (после релиза — через SQLCipher).

---

## 📅 Что добавить в v0.2

1. Полный форвард с пересборкой IP+UDP заголовков.
2. Friction-пауза + Hard Mode.
3. Подключение SQLCipher + Keystore для ключа.
4. Экран «Лог попыток» в UI (через `BlockerDao.observeRecent()`).
5. UI для пользовательских правил (CRUD по `BlockRuleEntity`).
6. UI для онбординга и главного экрана (счётчик дней + сцена КПТ).
