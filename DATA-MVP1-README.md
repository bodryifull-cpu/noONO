# 🛡 noONO — Room-схема MVP-1

Документ к слою данных приложения noONO: единая Room-база (`AppDatabase`)
со всеми сущностями MVP-1 + DAO + репозитории + enum-типы. Это **фундамент**
для всех последующих экранов (главный, календарь, карточка срыва, дневник,
зал славы, аналитика, настройки).

> **Статус (срез MVP-1 завершён).** Всё из этого документа реализовано
> и выше: экраны 2.1–2.8 построены на этих репозиториях. Добавлены
> пакеты, которых не было в исходном плане:
> - `data/app/rules/` — `OrderRuleEngine` (state-based вручение орденов
>   и повышение ранга по изменениям `valour_total`), `AnalyticsEngine`
>   (тепловая карта, ассоциативные правила, частотный анализ — rule-based,
>   без ИИ), `TriggerDictionary` (русские триггер-слова → авто-теги);
> - `data/app/export/` — `DataPortabilityRepository` (экспорт JSON без
>   секретов через SAF + полное удаление прогресса с сохранением PIN);
> - `system/reminder/` — ежедневный чек-ин (inexact AlarmManager);
> - `system/disguise/` — маскировка иконки через activity-alias;
> - `system/security/` — биометрический вход (BiometricPrompt).
>
> Безопасность дозаполнения: будущие даты отклоняются на двух уровнях
> (UI + репозитории), прошлый срыв не роняет действующий стрик,
> `last_relapse_date` монотонен, даты валидируются `LocalDate.isValid`
> (строгий regex + round-trip против lenient-парсинга).

VPN-прототип (см. `VPN-PROTOTYPE-README.md`) и слой данных — два разных среза
проекта. Оба используют одну и ту же `AppDatabase` (всё под одним
SQLCipher-ключом).

---

## 📁 Новая структура слоя данных

```
app/src/main/java/com/noono/app/data/
├── consent/
│   └── ConsentRepository.kt            # (без изменений, из VPN-раунда)
├── blocker/                            # (без изменений, из VPN-раунда)
│   ├── BlockRuleEntity.kt
│   ├── AccessAttemptEntity.kt
│   └── BlockerDao.kt
└── app/                                # ⭐ НОВОЕ — MVP-1 слой данных
    ├── AppDatabase.kt                  # 11 таблиц, миграции, seed single-row
    ├── enums/
    │   ├── DayStatus.kt                # CLEAN / RELAPSE / URGE_WON / EMPTY
    │   ├── DailyDeedType.kt            # 5 ежедневных подвигов + награды
    │   ├── OrderType.kt                # 6 орденов + тиры (bronze..grand)
    │   ├── OrderTier.kt                # BRONZE/SILVER/GOLD/GRAND
    │   └── KnightRank.kt               # 5 рангов + minValour + motto
    ├── entity/
    │   ├── DayEntity.kt                # days
    │   ├── RelapseEntity.kt            # relapses (FK → days, diary_entries)
    │   ├── UrgeEntity.kt               # urges (FK → days)
    │   ├── DiaryEntity.kt              # diary_entries (FK → days, relapses, urges)
    │   ├── DailyDeedEntity.kt          # daily_deeds (UNIQUE date+type)
    │   ├── ValourTotalEntity.kt        # valour_total (single-row)
    │   ├── OrderEntity.kt              # orders (UNIQUE type+tier)
    │   ├── KnightRankEntity.kt         # knight_rank (single-row)
    │   └── SettingsEntity.kt           # settings (single-row)
    ├── dao/
    │   ├── DayDao.kt                   # CRUD + range queries
    │   ├── RelapseDao.kt               # + topTriggers через CSV-агрегацию
    │   ├── UrgeDao.kt
    │   ├── DiaryDao.kt                 # LIKE-поиск (FTS в v1.0)
    │   ├── DailyDeedDao.kt             # UNIQUE-aware insert + атомарный markCompleted
    │   ├── ValourDao.kt                # атомарные UPDATE-инкременты
    │   ├── OrderDao.kt                 # UNIQUE(type,tier) — повторное вручение no-op
    │   ├── KnightRankDao.kt
    │   └── SettingsDao.kt              # частичные UPDATE для каждой группы настроек
    └── repository/
        ├── DayRepository.kt            # markClean/markRelapse/markUrgeWon + стрик
        ├── RelapseRepository.kt        # CRUD + topTriggers + aggregateTriggerTags()
        ├── UrgeRepository.kt           # record() — единая точка SOS → Relapse/Urge
        ├── DiaryRepository.kt          # CRUD + поиск
        ├── DailyDeedRepository.kt      # complete() идемпотентно + Доблесть
        ├── ValourRepository.kt         # onCleanDay/onRelapse/onUrgeWon/onDeed + observe
        ├── OrderRepository.kt          # award() идемпотентно
        ├── KnightRankRepository.kt     # reevaluateAfterValourChange
        ├── SettingsRepository.kt       # обёртки над SettingsDao
        └── util/
            └── LocalDate.kt            # YYYY-MM-DD <-> epoch, dayOfWeek, hourOfDay
```

---

## 🗂 Таблицы (11)

| Таблица | Назначение | Ключевые поля | Связи |
|---|---|---|---|
| `days` | Запись на календарный день | date (PK), status, checkin_mood, is_frozen | — |
| `relapses` | Карточка срыва (ABC-дневник) | datetime, tags_csv, mood_before/after, urge_intensity, free_text | day_id → days |
| `urges` | Фиксация тяги (SOS) | datetime, coped, used_sos, duration_seconds, trigger_word | day_id → days |
| `diary_entries` | Запись дневника | datetime, text, mood, auto_tags_csv, user_tags_csv | day_id → days, related_relapse_id, related_urge_id |
| `daily_deeds` | Ежедневный подвиг | date, type, completed, valour_awarded | UNIQUE(date, type), day_id → days |
| `valour_total` | Накопители (single-row) | total_valour, total_clean_days, best_streak_days, current_streak_start | — |
| `orders` | Рыцарский орден | type, tier, awarded_at, motto, retained | UNIQUE(type, tier) |
| `knight_rank` | Текущий ранг (single-row) | current_rank, achieved_at, valour_at_achievement | — |
| `settings` | Настройки (single-row) | pin_hash/salt, start_date, reminder_time, disguise_*, risk_window_*, hardmode_* | — |
| `block_rules` | Правила блокировки доменов | domain, kind (EXACT/WILDCARD/ALLOW), source, enabled | — |
| `access_attempts` | Лог попыток доступа | domain, timestamp, blocked, query_type | — |

Все single-row таблицы имеют PRIMARY KEY = 1 и сидируются в `onCreate`.

---

## 🎯 Enum-типы (5)

| Enum | Значения | Где используется |
|---|---|---|
| `DayStatus` | CLEAN, RELAPSE, URGE_WON, EMPTY | days.status — статус дня на календаре |
| `DailyDeedType` | MORNING_OATH(+10), REPELLED_ASSAULT(+25), PEN_CONFESSION(+15), MIND_PATROL(+20), NIGHT_GUARD(+30) | daily_deeds.type — награды за день |
| `OrderType` | IRON_WILL, NIGHT_WATCH, CHRONICLER, STEADFASTNESS, REVIVED, GRAND_MASTER | orders.type — 6 видов орденов + пороги тиров |
| `OrderTier` | BRONZE, SILVER, GOLD, GRAND | orders.tier — материал медальона |
| `KnightRank` | NEWCOMER(0), SQUIRE(500), KNIGHT(2000), COMMANDER(5000), GRAND_MASTER(15000) | knight_rank.current_rank — ранг рыцаря |

---

## 🧠 Ключевые инварианты (анти-стыд)

Эти гарантии проверены в коде и в тестах:

1. **Срыв НЕ отбирает Доблесть** — `ValourRepository.onRelapseMarked()` обнуляет
   только `currentStreakStart`. `totalValour`, `bestStreakDays`, `totalCleanDays`
   остаются нетронутыми.
2. **Срыв НЕ отбирает ордена** — `OrderEntity.retained = true` по умолчанию,
   в DAO нет метода для отзыва.
3. **Срыв НЕ понижает ранг** — `KnightRankRepository.reevaluateAfterValourChange()`
   повышает ранг, но никогда не понижает.
4. **Атомарность счётчиков** — все мутации в `valour_total` идут через
   `UPDATE … SET x = x + :delta`, чтобы не было race condition между
   параллельными событиями.
5. **Идемпотентность наград** — повторное выполнение подвига / вручение ордена
   не начисляет Доблесть повторно (UNIQUE + IGNORE).

---

## 🧪 Тесты (чистая JVM-логика)

```
app/src/test/java/com/noono/app/data/app/
├── enums/
│   ├── DailyDeedTypeTest.kt           # контракт: сумма 100/день
│   ├── KnightRankTest.kt              # forValour / next / fromString
│   ├── KnightRankProgressionTest.kt   # пороги достижимы за разумное время
│   └── OrderTierTest.kt               # forProgress по тирам
├── repository/
│   ├── AggregateTriggerTagsTest.kt    # CSV → List<TriggerCount>
│   └── util/
│       └── LocalDateTest.kt           # round-trip + shift + daysBetween
```

Покрытие:
- **DailyDeedType**: 5 кейсов — все награды, все > 0, max=100/день.
- **KnightRank**: 11 кейсов — forValour по всем порогам, next-цепочка, fromString.
- **KnightRankProgression**: 6 кейсов — пороги монотонны, достижимость (SQUIRE за ≤7 дней, KNIGHT за ≤31, COMMANDER за ≤75, GRAND_MASTER за ≤200).
- **OrderTier**: 4 кейса — forProgress для всех тиров.
- **AggregateTriggerTags**: 7 кейсов — агрегация, нормализация, topN, пустые значения, сортировка, одиночный тег.
- **LocalDate**: 7 кейсов — round-trip, daysBetween, shift (включая через год), today формат.

> Тесты DAO на in-memory Room — в `androidTest`:
> - `AntiShameInvariantTest` — инварианты анти-стыда;
> - `RepositorySafetyTest` — безопасность дозаполнения (прошлое не роняет
>   стрик, будущее отклоняется), идемпотентность «Исповеди пером»,
>   вручение орденов движком.

---

## 🔌 Подключение (Hilt)

`AppModule.kt` (обновлён):

```kotlin
@Module @InstallIn(SingletonComponent::class)
object AppModule {
    @Provides @Singleton
    fun provideAppDatabase(@ApplicationContext ctx: Context): AppDatabase =
        AppDatabase.build(ctx)

    // Трекер и дневник
    @Provides fun provideDayDao(db: AppDatabase): DayDao = db.dayDao()
    @Provides fun provideRelapseDao(db: AppDatabase): RelapseDao = db.relapseDao()
    @Provides fun provideUrgeDao(db: AppDatabase): UrgeDao = db.urgeDao()
    @Provides fun provideDiaryDao(db: AppDatabase): DiaryDao = db.diaryDao()

    // Геймификация
    @Provides fun provideDailyDeedDao(db: AppDatabase): DailyDeedDao = db.dailyDeedDao()
    @Provides fun provideValourDao(db: AppDatabase): ValourDao = db.valourDao()
    @Provides fun provideOrderDao(db: AppDatabase): OrderDao = db.orderDao()
    @Provides fun provideKnightRankDao(db: AppDatabase): KnightRankDao = db.knightRankDao()

    // Системные
    @Provides fun provideSettingsDao(db: AppDatabase): SettingsDao = db.settingsDao()

    // VPN (из BlockRuleEntity/AccessAttemptEntity — DAO остался в data/blocker/)
    @Provides fun provideBlockerDao(db: AppDatabase): BlockerDao = db.blockerDao()
}
```

Все репозитории — `@Singleton class … @Inject constructor(…)`, Hilt
подхватывает их автоматически.

---

## 🚀 Что готово к следующим срезам MVP-1

Готовая основа (DAO + репозитории) для всех последующих экранов. Можно
сразу строить UI на этих репозиториях:

| Фича | Что использует |
|---|---|
| Главный экран (счётчик дней, фаза, SOS) | `DayRepository.currentStreakDays()`, `ValourRepository.observe()`, `SettingsRepository.get()` |
| Календарь | `DayRepository.observeRange(start, end)` |
| Карточка срыва (ABC) | `RelapseRepository.insert/update`, `DiaryRepository.newEntry` |
| Дневник | `DiaryRepository.observeAll/search` |
| Зал Славы | `OrderRepository.observeCollection/loadRecentAwards`, `KnightRankRepository.observe` |
| Аналитика (топ-триггеры, тепловая карта) | `RelapseRepository.topTriggers`, `UrgeRepository.observeInRange`, `LocalDate.dayOfWeek/hourOfDay` |
| Настройки | `SettingsRepository` (полный CRUD) |
| PIN | `SettingsRepository.setPinHash/clearPin/isPinSet` |

В v1.0 добавим:
- SQLCipher-шифрование через `SupportFactory` с ключом из PIN.
- `relapse_tags` + FTS-индекс для быстрого поиска и подсчёта.
- Auto-migration между версиями схемы.
