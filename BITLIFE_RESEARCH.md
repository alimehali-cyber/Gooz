# BitLife — Thorough Research Report
### What the game is, exactly how it plays, and an original-development compliance plan for a Persian life-simulator app

*Compiled: 2026-12-07 · Sources listed at the end · For internal product-planning purposes. This is research and general information, not legal advice.*

---

## Part 1 — What BitLife Is

### 1.1 Identity card

| Field | Value |
|---|---|
| Official title | **BitLife – Life Simulator** |
| Genre | Text-based life simulation / choice-driven RPG sandbox |
| Developer / publisher | **Candywriter, LLC** — Miami Beach, Florida, USA |
| Founded | 2006 by **Kevin O'Neil** (CEO) and **Nadir Khan** (COO); profitable from year one; among the original **552 apps** on the App Store at its 2008 launch |
| Owner | **Stillfront Group AB** (Swedish gaming conglomerate) since April 2020 — Candywriter still operates independently under its founders with ~13 full-time staff |
| Release | iOS **September 29–30, 2018**; Android **February 4–5, 2019** |
| Platforms | iOS, Android (offline-capable). **No official browser version** — browser "unblocked" copies are unofficial clones |
| Engine | Reported to be **Unity** (single-sourced; see accuracy caveats) |
| Price | Free-to-play, ad-supported, with a large à-la-carte in-app-purchase catalog |
| US age rating | Launched 12+ → raised to **17+** (late 2021) → currently **18+** on the US App Store |
| Languages (late 2026) | English, French, German, Portuguese, Spanish (regional standalone apps are being consolidated into the main app) |
| Ratings | ≈4.8★ / 1.8M ratings (iOS); ≈4.4★ / 1.2M+ reviews (Google Play) |
| Scale | 42M downloads (2020) → 130M+ (2025–26, third-party) → official claim **174M+** (Aug 2026); ~1M+ daily active users |

**One-sentence description:** A single-player, almost-entirely-text mobile game where you guide a randomly generated character from birth to death by tapping an **"Age"** button and picking options from menus — no 3D world, no avatar, no joystick; just stat bars, event cards, dark humor, and consequences.

### 1.2 Why it exists / design philosophy

- Candywriter's official site states events are **hand-written and designed by the team** (not auto-generated), which drives the game's signature tone: realistic life decisions mixed with satire, absurdity and dark humor.
- Deliberately plain presentation ("a plain text game") was a cost strategy: no graphic asset production, enabling a tiny team, frequent content updates, and **$0 launch marketing** — it hit #1 organically.
- At acquisition, BitLife mixed "casual and mid-core" elements into what Stillfront called a **"mash-up"** — hard to copy, highly sticky, with long retention driven by a content-update pipeline ([Stillfront investor deck, Apr 2020](https://mb.cision.com/Main/17840/3095736/1235177.pdf)).

### 1.3 Timeline

| Date | Event |
|---|---|
| 2006 | Candywriter founded in Miami (word games, coloring books, casual apps) |
| 2008 | Among the first 552 App Store apps |
| 2018-09-29/30 | **BitLife launches on iOS**; hits **#1 overall App Store in US, UK, Canada, Australia** in 2018 with zero marketing spend |
| 2018-11 | Ribbons system added (iOS) |
| 2019-02-04/05 | **Android release** |
| 2019-06-17 | **Acquires rival life-sim InstLife**; merges features; InstLife later delisted — major controversy |
| 2019-09 | "Ketchup" updates begin closing the Android/iOS feature gap |
| 2019-10 | Tests making **Bitizenship a subscription** (Canada/Australia) — reversed after backlash |
| 2019-03 / 2019-12 | **Generations** (legacy play) on iOS / Android |
| 2020-02 | "Mind & Body" update (new faces, UI) widely criticized as "creepy" |
| 2020-04-23/29 | **Stillfront acquires Candywriter**: $74.4M upfront, earn-outs to a $195M cap |
| 2021-09-29 → 11-02 | Hyped "biggest update" revealed to be spin-off **DogLife** → community meltdown (see Part 7) |
| 2021-11 | Age rating raised **12+ → 17+** after content backlash |
| 2022-01-03 | **CatLife** released (DogLife reskin with cats) |
| 2022-03 | **Movie Star / paid Job Packs** controversy — "Bitizenship includes all future updates" promise dispute |
| 2025-10-30 | **Vampire Mode** (paid) released |
| 2025-12-11 | **Seasons / BitPass** live-service system launched |
| 2026-01 | Final job pack **Music Producer** + free **SoundCloud** social integration |
| 2026-06-11 | **Ultimate Fighter Mode** (paid, 200+ moves, interactive MMA mini-game) |
| 2026-07-29 | Last Google Play update in this window (v3.24.x era; App Store reached ≈3.28 by early Dec 2026) |
| 2026-11-16 | **Magic Mode** (paid — spells, potions, covens) |
| 2026 (during year) | Regional language apps (FR/PT/ES/DE/BR) retired into the main app; users report lost purchases |

---

## Part 2 — Exact Gameplay

### 2.1 The core loop

1. **Start a life** — "New Life" → **Random Life** (everything rolled: name, gender, country/city, parents, stats) or **Custom Life** (choose name/gender/country; appearance is randomized unless you own the character editor).
2. The journal opens at age 0: parents + their occupations, birthday/star sign, conception method, siblings, pets, starting stats.
3. **Press the Age button** (big "+", lower-middle of the screen). Time advances **1 year** (or **6 months** if half-year age-ups are enabled in settings).
4. A **year summary** appears: what happened, stat deltas, new events. Random pop-ups force **choices** (each with 2+ options) whose effects can be immediate or delayed.
5. Between age-ups, freely use the **four tabs** to act: *Occupation, Assets, Relationships, Activities* (plus pop-up event cards).
6. Repeat until **death** → **tombstone screen** → ribbon, life summary, legacy options → new life.
7. A typical life takes **10–20 minutes**; the entire game is one long session of "what would you do?"

Design notes that matter: there is **no fail state and no correct playthrough** — everything is probability-driven (RNG) layered on your stat values and choices. The fun is storytelling, replayability, and shareable absurd outcomes.

### 2.2 Screen layout

- **Top:** character profile (name, age, country, career/education line).
- **Bottom:** **stat bars** (always visible) + the **Age (+) button**.
- **Tabs/menus:** Occupation (jobs, military, business), Assets (money, houses, cars, pets, heirlooms, investments), Relationships (every NPC with their own relationship bar), Activities (the huge action list — see 2.10), plus Social Media screens, Journal, Cemetery, Achievements, Marketplace.
- Everything is **tap/click only** — no movement keys, no real-time action (except small mini-games).

### 2.3 Stats system (exact)

**Base bars (0–100%):**

| Stat | Starting range | Governs |
|---|---|---|
| **Happiness** | 50–100 | Mental state, relationship outcomes, some event outcomes; easiest to move; can crash to 0 on tragedy |
| **Health** | 80–100 | Longevity, illness resistance; near-100% players often live past 100 |
| **Smarts** | 0–100 | Grades, university admission, job qualification; hardest to raise, hard to lower; inherited partly from parents |
| **Looks** | 0–100 | Dating success, modeling/acting/fame eligibility, clubbing; inherited from parents |

- Bar colors: **green 31–100%, orange 13–30%, red 0–12%**; a warning icon appears below 13%.
- Bars **drift randomly** every age-up; activities (gym, library, meditation, doctor, etc.) nudge them deliberately.
- **Boosts** (added May 2019): watch an ad for a stat boost (e.g. +16 Smarts) — free players only.
- **Conditional extra bars:**
  - **Fame** — appears if you hold a fame career (actor, model, musician, athlete, influencer, chef, writer, DJ, reporter, politician, etc.). Rises with good publicity (posts, interviews, books, verified accounts, commercials); falls with age, prison, inactivity, scandals, bad appearances. If it hits 0 you lose the "famous" status.
  - **Respect** — replaces Fame for royalty.
  - **Approval** — appears if you become governor/mayor (politics); low approval loses re-election.
  - **Role-specific sub-stats for famous jobs:** *Popularity* (musicians — albums, tours), *Greatness* (athletes — competitions), *Reputation* (actors — show performance).
- **Hidden stats:**
  - **Karma** — never shown as a main bar during play; visible via meditation or on the gravestone; rises with kind actions, falls with bad ones (see 2.12). High karma = longer life, smoother events.
  - **Relationship bars** — one per NPC (0–100). Below a threshold they refuse to interact.
  - **Parent attributes** hidden on NPCs: *Generosity* and *Money* (determine pocket money, cars after the driving test, college tuition, inheritance size).

### 2.4 Life stages & age gates

| Age | Stage / unlocks |
|---|---|
| 0–2 | Infant (first words, vaccinations, parental care events) |
| 3–11 | Child; **school starts ~age 6** (5–8 by country); stat-raising activities unlock at **12**; dating possible from **10** |
| 10–15 | Menarche (female characters, random) |
| ~10–14 | Secondary school begins (varies by country) |
| 14 | Part-time / freelance jobs unlock |
| 15–19 | Driving test (road-sign quiz; pass = license, sometimes a parental car) |
| 16 | Final basic schooling in some countries |
| 18 | "Adult" gate: house purchase, clubbing, vacations, emigration, gambling, most crime, lawsuits, wills, all remaining activities |
| 18–22ish | University / specialized school / military / work (varies) |
| 25 | Adoption, sterilization, IVF, vasectomy unlock (deliberately later than legal adulthood) |
| 65+ | Elder; retirement (age varies by country; most jobs force retirement eventually; pensions) |
| ~100+ | Death risk climbs sharply; **absolute observed cap ≈ 125** |
| — | Character visual stages: baby 0–2, child 3–11, teen/young 12–20, adult 21–44, older adult 45–64 (grey hair possible), elder 65+ |

Country matters: laws (gambling legality, same-sex marriage, taxes — e.g. zero tax in Saudi Arabia), school ages, driving age, cost of living, income, life expectancy, and random danger events differ per country.

### 2.5 Education

Elementary → middle/secondary → (post-2019 School Update) **interactions with faculty and classmates, clubs, cliques, sororities/fraternities** (country-dependent) → high school diploma → options: **university (50+ majors)**, community college, vocational paths, military, gap year, or straight to work → graduate/professional schools: **medical school, law school, veterinary school**, etc. Grades matter: GPA gates admission and elite careers. Scholarships exist. Dropping out is a viable (bad) path.

### 2.6 Careers & money

- **150+ professions**: entry-level (retail, food service, manual labor) → office/corporate ladders with promotions → professions requiring degrees (doctor, lawyer, engineer, accountant) → public service (police, firefighter, politician, military) → entertainment (actor, musician, model, writer, chef, DJ, reporter, influencer) → sports → special careers locked behind paid Job Packs (Mafia, secret agent, movie star, music producer, etc.) → own a business (own/operate, staff, pricing) → crime as a "career."
- **All jobs:** an interview (a simple question), weekly **hours** (up to ~70h/wk — overwork risks hypertension/heart attack), salary, yearly performance ("work harder" raises promotion odds), the option to quit/retire.
- **Fame track:** certain jobs generate fame → fame bar → fame activities (photo shoots, talk shows, book publishing, commercials) → celebrity random events (stalkers, paparazzi, feuds with other celebs) → the **Famous** ribbon.
- **Money:** salary → expenses → bank balance (can go negative) → assets (real estate, vehicles, investments via Investor pack, businesses) → **inheritance** across generations; bankruptcy possible; lottery/casino/gambling as shortcuts.

### 2.7 Relationships & family

- Every NPC (parents, siblings, grandparents, aunts/uncles/cousins, children, grandchildren, lovers, friends, exes) has a **relationship bar**.
- Actions: chat, compliment, gift (money, cars, heirlooms), spend time (a "Spend Time With All" mass button exists — ad-gated for free players), argue, insult, apologize.
- Romance: date → serious relationship → **prenup offer** (especially with wealth gaps) → marriage → children (biological or adopted) → divorce/cheating/custody battles → arranged-marriage events in some cultures (parents' "religiousness" stat).
- Family dynamics affect happiness, karma, and money (tuition, pocket money, inheritance). Low relationship bars = refusal to interact. Continuing as your **child** after death is the legacy loop.

### 2.8 Crime, prison & mini-games

**Crime menu with minimum ages:**

| Crime | Min age |
|---|---|
| Delinquent behavior, pickpocketing, porch piracy, shoplifting | 8 |
| Burglary | 10 |
| Grand theft auto, murder | 14 |
| Bank robbery, embezzlement (requires a job), train robbery | 16 |
| Hiring a hitman | 18 |

- Outcomes are RNG vs. stats (Looks helps crime? — luck and smarts factor in); success = money, failure = arrest, trial, prison sentence.
- **Prison is a full sub-game:** sentence length by crime/security level; options include starting trouble, joining gangs (Bitizen-only), appealing, escaping.
  - **Escape mini-game:** grid-based stealth puzzle — you move stepwise, the guard moves **twice per your one step**; difficulty scales with security level.
  - **Riot mini-game:** a *Snake*-inspired maze event.
- Other mini-games: **driving test** (road-sign meanings), **pilot/boating license exams** (flight school + 40 hours required for pilot), **blackjack** at the casino, **MMA fighting** (Ultimate Fighter Mode: interactive bout, timing/choice-driven), plastic-surgery outcome rolls, audition slider matching (e.g. modeling themes).

### 2.9 Assets & finance

Houses (with room design), land/ranches (needed for horse/llama farms), cars (dealers, road trips), boats, jets, jewelry, clothing/accessories, pets (shelter, cat/dog breeders, exotic dealer, pet store; 4-pet cap for free players), **heirlooms** (one free daily pull since Aug 2019; appreciates exponentially; passed to heirs; can be refurbished/played with/sold/donated). Investments (stocks etc. via Investor expansion). Taxes vary by country; estate tax can hit inheritance.

### 2.10 Activities catalog (the action list)

| Activity | Notes / min age |
|---|---|
| Adoption | Pick from up to 6 juveniles (price, stats, backstory); available 18, official 21 |
| Crime | See 2.8 |
| Driving / pilot / boating licences | Quiz-based; ages vary by country (15–19 driving) |
| Emigrate | Random country choices, cost involved, resets some context |
| Identity | Gender identity (cis/trans/non-binary/genderqueer), name change, sexuality — from age 4 |
| Lawsuits | Sue surgeons (botched surgery), assaulters, corrupt police — 18 |
| Lottery | 1 or 10 tickets/yr; rare win = Jackpot achievement — 18 |
| Plastic surgery | Botox, BBL, facelift, liposuction, rhinoplasty-style options, sex-change surgery, etc. — 18 |
| Pets | Shelter/breeders/exotic/ranch as above |
| Social media | See 2.11 |
| Gambling/casino, horse races | Blackjack mini-game; bet on 5 horses or watch — 18 |
| Sweepstakes | Paid entries, win cars/boats/jewelry — 18 |
| **Surrender** | Ends the life immediately; always awards the *Wasteful* ribbon; warned with "Don't end the life of (name)!"; at any age incl. 0 |
| Time Machine | Rewind 1/3/5/10/15/20 years for a fee ($0.99 pack) |
| Vacation | Cruise and other trips — 18 |
| Will / Testament | Divide estate equally, all to one heir, or charity; excluded relatives may argue — 18 |
| Mind & Body | Gym, library, meditation, doctor, therapist, rehab, salon/spa, movie theater (many ad-gated for free players) |
| Witch doctor, doctor, dentist, optometrist | Health/curse/eyesight events |

### 2.11 Social media simulation

Seven in-game platforms: **Facebook, Instagram, TikTok, Twitch, Twitter, YouTube** + an adult-platform parody (wiki-named "Zywjqlyd"). Mechanics: post/tweet, reply to celebrities, troll, buy followers, request verification, monetize (YouTube >1k subs; the parody platform's subscription/tips/wishlist system is reportedly one of the highest in-game incomes), livestream length options (Twitch), suspension for spam/abuse. Verified accounts + 1M followers → influencer status; feeds the **Influencer** ribbon (10M followers on every platform is the hard version). Fame careers use these screens for publicity.

### 2.12 Karma (exact behavior)

- **Raised by:** apologizing, calling police, complimenting, giving gifts/money/cars to family and the homeless, donating heirlooms, helping friends, saving a life, serving the military, Mind & Body activities, supporting friends through problems.
- **Lowered by:** arguing, assaulting, crime, insulting, not saving a life, passing on STDs, cheating, abandoning children/pets, prison time, skipping funerals, trying drugs, covering up bad deeds.
- **Effects:** high karma → longer life, better event odds; shown at death (with overall happiness) and via meditation; certain ribbons (Model Bitizen — secret) require good karma.

### 2.13 Death, tombstone, ribbons & achievements

**Tombstone shows:** ribbon, name, age at death, net worth, residence, career, education, children/grandchildren, lovers, murders, years in prison, cause of death, funeral attendees, life epitaph, plus final **happiness and karma** bars. (Under 18: reduced summary.) Options: read full journal, bulldoze from cemetery, share, continue.

- **Ribbons** (gravestone badges; **40 as of recent counts**, 4 secret; earlier sources say 30 — version drift): awarded by *how* you lived — e.g. **Famous, Fertile, Generous, Geriatric (120+), Globetrotter (20+ countries), Gold Digger, Hero, Highroller ($1M casino), Houdini (10+ escapes), Influencer, Jailbird, Lazy, Loaded ($20M+), Lustful, Rich ($1M+), Stupid, Unlucky, Wasteful, Family Guy, Cat Lady, Cunning, Deadly, Model Bitizen (secret)**. Specific conditions are precise (e.g. Fertile: (2×children)+grandchildren ≥ 15; Rich vs Loaded precedence at $20M).
- **Achievements** (Game Center / Google Play Games): age milestones (Octogenarian → Mega-centenarian 120), generational marathons (**500 / 1000 / 5000-year lineages** — Bitizen-gated), max fame, K-Pop (famous Korean singer), Jackpot, etc.
- **Cemetery:** all previous lives viewable.

### 2.14 Generations (legacy mode)

- iOS March 2019 / Android Dec 2019.
- After death, **continue as any living child** (biological, adopted, or step); you start **at the age you were when the parent died**, inheriting money (minus estate tax in some countries), assets (minors' houses/cars are auctioned, proceeds kept), and **heirlooms**; the will determines the split.
- Spouses are not playable successors.
- **Bitizens: unlimited generations; free players: 2** (wiki text at one point says "once" — treat as version-dependent).
- Multi-generational wealth compounding makes ribbons like Loaded easier; achievement chasing ("Living Legacy" 5000 years) is the ultra-endgame.

### 2.15 Challenges, seasons & live-ops

- **Challenges** (limited-time): fixed objectives (born in X place, become Y, reach $1B, marry royalty…) with rewards; 6,800+ completed in one reported year.
- **Seasons** (since Dec 2025): daily tasks → **Bits** currency; community goals unlock permanent free content; seasonal reward tracks; premium **BitPass** tier; rotating themed seasons (Holiday, Villain, New Year) and **Special Lives** (playable scenarios).
- Constant content updates every 2–4 weeks historically (45+ major iOS updates), often incorporating fan suggestions.

### 2.16 Settings & platform behavior

- Half-year age-up toggle; offline play confirmed; cloud/save per device; ads everywhere for free players (new-life screen, boosts, "spend time with all", random interstitials); **Remove Ads** IAP exists as an alternative to premium tiers.
- Death ends the run — no manual mid-run saves (except Time Machine rewinds, which are purchases).

---

## Part 3 — Content catalog: paid modes, jobs & expansion packs

| Category | Items |
|---|---|
| Premium membership | **Bitizenship** (ads off, unlimited generations, dark mode, hitmen, prison gangs, teacher/boss interactions, exotic pets, appearance change, etc.) |
| Editors | **God Mode** (create/edit any character's stats, looks, talent, royalty status — cannot change birthdate/conception/siblings) |
| Career unlocks | **Boss Mode** (full job tree) + individual **Job Packs** ($1.99 each era; Movie Star, Modeling, Musician, Criminal, etc.; final pack = Music Producer, Jan 2026) |
| System expansions (~$7.99 each) | Landlord, Black Market, Cult, Zoo, Secret Agent, Casino, Movie Director, Racing, Investor |
| Alternate-life modes | **Vampire Mode** (Oct 2025: essence, feeding, hypnosis, hunters, bloodlines, Vampire Lord), **Magic Mode** (Nov 2026: 30+ spells, potions, familiar, Good/Evil coven, ranks, inherited Tome — first spell free), **Ultimate Fighter Mode** (Jun 2026: street fights, 200+ moves, league, coaches, rivalries) |
| Utility | **Time Machine** ($0.99), **Remove Ads** ($2.99), **Challenge Vault**, Aura Ring & other marketplace items |
| Free additions | SoundCloud social platform, Seasons daily tasks, Streaks, Boosts (ad-gated) |

Bundle: **Bitizenship + God Mode** ($14.99–15.99). Prices vary by country; the catalog keeps growing — as of late 2026 the total à-la-carte cost to own everything runs well past **$100**.

---

## Part 4 — Monetization & business numbers

- **Revenue mix at acquisition:** **>60% in-game advertising**, rest IAP. FY2019: **~$26M revenue, ~$15M EBIT (59% margin)**, ~85% of Candywriter bookings from BitLife; ~70% of installs organic; ~$0.73 revenue per download overall.
- **Acquisition (Apr 2020):** $74.4M upfront ($37.5M in 708,463 Stillfront shares + $36.9M cash) + earn-outs up to **$120.6M** tied to FY2020–22 EBIT (50/50 cash/shares) = **$195M max**; EV/EBIT 4.9×–12.8×.
- **Users:** 1.2M DAU / 7.8M MAU (2020); ~80% of players aged **18–34**; still ~1M+ DAU in 2026; US weekly users peaked **2.78M** (late 2023) at ~$500K/week revenue.
- **Downloads:** 42M (Apr 2020) → top-5 most-downloaded iOS game of 2019 → 130M+ (2025–26) → official **174M+** (Aug 2026); Google Play bucket 50–100M+ installs.
- **Engagement:** 72M virtual lives played in a single year (Nov 2021–2022); average life expectancy **48 years**, record **124**; 600K+ challenge tasks completed in that window ([Goodgame Studios, Nov 2022](https://goodgamestudios.com/blog/72-million-virtual-lives-in-one-year-bitlife-impresses-internationally/2022/11/25/)).

---

## Part 5 — Spin-offs & ecosystem

- **InstLife (acquired Jun 2019):** the main Android rival; Candywriter bought it, merged features (politics, sports, social media, military content), then **delisted it and shut down its subreddit** — long-running "killed the competitor" grudge in the community. (InstLife had unique ideas later mirrored in BitLife: beggars, business ownership, 1970–2050 birth-year selection, live country economies.)
- **DogLife** ("BitLife Dogs", Nov 2, 2021): play as a dog (breed, habitat: home/stray/shelter/pet store; stats: Happiness, Health, Cuteness, Love, Respect; tricks, dominance hierarchy, escape mini-games). 4.6★ but launched into controversy (Part 7).
- **CatLife** ("BitLife Cats", Jan 3, 2022): near-reskin of DogLife with cats; criticized as redundant (DogLife premium already let you play as a cat).
- **Localized apps:** German *BitLife: Lebenssimulator* (Goodgame Studios, Nov 2021) plus French/Portuguese/Spanish/Brazilian versions with localized economies, culture, and influencer marketing (Gnu in Germany, Jazzghost in Brazil; TikTok/Instagram campaigns; 100K+ followers on PT channels alone). **All regional apps are being retired into the main app during 2026**, sparking lost-purchase complaints.
- **Unofficial ecosystem:** dozens of browser clones ("BitLife unblocked"), fan wikis, guide sites, APK-mod sites — none official; Candywriter warns only to install from official stores.

---

## Part 6 — Controversies & criticism (full record)

1. **InstLife acquisition (2019)** — buy-out-and-delete of the main competitor; feature absorption; subreddit shutdown.
2. **Subscription scare (Oct 2019)** — Bitizenship-as-subscription tested in CA/AU; reversed after unanimous backlash.
3. **Android neglect & the "ketchup" era** — iOS years ahead; a Dec 2019 Android update caused **random save deletion** (patched Jan 2020); long feature lag bred lasting resentment.
4. **"Mind & Body" faces (Feb 2020)** — new character faces called "creepy," UI "too big"; custom scenarios removed.
5. **The DogLife meltdown (Sep–Nov 2021)** — the promised "biggest update ever" was a separate spin-off; the official Twitter **openly insulted critics**; the official subreddit (moderated by the devs) **deleted posts and permanned users for criticism** (spawning **r/BitLifeRebels**); DogLife shipped with a "hump" activity usable **on humans, including minors**, plus other sexual content at a **12+ rating**. Fallout: feature removed, rating raised to 17+, devs admitted the rating questionnaire was wrong, mass refunds, lasting trust damage.
6. **BitLife's own content/rating disputes (2021–)** — recurring waves over pedophilic-/zoophilic-adjacent scenarios, allegations that **critical 1-star reviews were removed**, age rating raised 12+ → 17+; a June 2026 investigative piece documented **130M downloads with no age verification**, kids playing an adult-rated game, and quoted academics on its reward-compulsion design ([Analyst News, Jun 2026](https://www.analystnews.org/posts/inside-bitlife-the-addictive-cartoon-app-where-kids-can-live-a-life-of-crime)).
7. **"All future updates" dispute (2019–2022)** — Bitizenship was advertised as including all future updates; when paid Job Packs arrived (Movie Star era), Candywriter declared an **arbitrary 31 Mar 2020 cutoff**, with screenshots showing the old promise still live on their site; a widely-documented "non-apology," review-bombing, and more subreddit bans followed ([r/HobbyDrama summary](https://www.reddit.com/r/HobbyDrama/comments/tbyjjl/video_games_bitlife_movie_star_update_greed/)).
8. **Paid-update backlash & refunds (2022)** — $1.99 job packs / $4.99 bundles announced last-minute; Apple refund waves; users banned for posting the devs' own tweets.
9. **Regional app shutdowns (2026)** — store removals of localized versions; users report purchases unrecoverable.
10. **General design criticism** — heavy ad load, à-la-carte paywall sprawl (everything-costs-extra model), cartoonish look masking mature content (crime, sex, drugs, simulated gambling) aimed at a young-skewing audience despite 17+/18+ ratings.

---

## Part 7 — Cultural impact

- **#bitlife: 131.5M+ views on TikTok**; #bitlifehacks 5.1M, #bitlifechallenge ~1M — a meme format in itself (absurd life stories, prison-escape flexes, "sperm start" jokes).
- Staple of YouTube gaming channels and Reddit (r/bitlife, r/BitLifeApp, r/BitLifeRebels — the last born from the ban drama).
- Defined the **modern mobile text life-sim** genre; constantly compared to *The Sims* (3D) and *Second Life*, but its niche is pure **narrative/RNG storytelling** — no graphics required, maximal shareability.
- Players share multi-decade sagas (25-generation runs, monk-to-110 stories, crime-to-CEO arcs); the ribbon/gravestone system was designed precisely to produce screenshot-friendly conclusions.
- In 2018 it proved a **zero-marketing, text-only** game could top the App Store — frequently cited in mobile-game business case studies (Stillfront's own deck used it as the centerpiece of its "mash-up" thesis).

---

## Part 8 — Technical notes & accuracy caveats

- **Engine:** Unity reported by one encyclopedia source; not officially confirmed. UI is simple 2D/menu-driven, so tech risk for a competitor is low either way.
- **Data-driven content:** thousands of hand-written event cards with choice-effect tables — the real moat is **content volume and tone**, not code.
- **Saves:** local per-device; offline play; no official cross-platform cloud (purchases restorable per store account).
- **Known source conflicts** (flagged for accuracy): iOS release 29 vs 30 Sep 2018; Candywriter founding 2006 (official/Stillfront) vs 2014 (one fan site — **2006 is correct**); ribbon count 30 (older) vs 40 (current); downloads 130M (third-party, 2025–26) vs 174M (official, Aug 2026); free-player generations "1" vs "2"; BitLife was also briefly listed as an HTML5/browser game by fan sites — **no official browser build exists**.
- The official site's own claim of "174M+" likely includes spin-offs/variants; treat marketing numbers as claims.

---

## Part 9 — Your Project: An Original Persian Life-Simulator Android App

### 9.1 Your stated requirements (verbatim intent)

> Build a **Persian Android gaming app** that would **look something like BitLife**, but with **no copying and no copyright infringement**, and with **NO BitLife mentions in the code or the app itself.**

### 9.2 What the law generally allows vs. forbids

**Allowed (in the US framework, which is the baseline for Google Play/IP hygiene — and largely mirrored internationally via Berne Convention principles):**

- **Game mechanics, rules, systems, and ideas are NOT copyrightable.** 17 U.S.C. §102(b): copyright "does not extend to any idea, procedure, process, system, or method of operation." The US Copyright Office states plainly: *"[c]opyright does not protect the idea for a game, its name or title, or the method or methods for playing it."* Once a game is public, others may build games on similar principles ([ABA Landslide article on videogame rules](https://www.americanbar.org/groups/intellectual_property_law/resources/landslide/archive/why-videogame-rules-are-not-expression-protected-copyright-law/), [FKKS Games Law Summit journal](https://fkks.com/uploads/news/Games-Law-Summit-Journal_Issue-1_2017.04.27_KANE.pdf)).
- So: **year-by-year aging, four stat bars, careers, relationships, crime/prison, ribbons/medals, generations, challenges** — these *ideas and systems* are fair game as a genre.
- Common genre conventions (*scènes à faire*) — school→job progression, marriage, jail — are unprotectable ([Clone Wars case survey](https://www.gamedeveloper.com/business/clone-wars-the-five-most-important-cases-every-game-developer-should-know)).

**Forbidden (this is where clones lose):**

| Do NOT | Why |
|---|---|
| Copy or adapt **code** (incl. from decompiled APKs) | Code is a protected literary work; translation to another language (Kotlin vs Java) does **not** launder infringement |
| Copy **text content**: event card wording, dialogue, jokes, ribbon names, descriptions, UI strings — even **translated into Farsi** | Translation of protected text is a **derivative work** — direct infringement |
| Copy **art, icons, logos, sounds, music, screenshots, the gravestone/ribbon artwork, emoji/iconography style, character faces** | Protected audiovisual expression |
| Mimic **"total concept and feel"** too closely (layout + color + typography + flow combined) | *Spry Fox v. Yeti Town* (Triple Town) and *Tetris Holding v. Xio Interactive* (Mino) show that even with new code/art, a substantially similar overall look can infringe; Tetris lost because the *combination* of visual choices was copied ([Gamedeveloper clone cases](https://www.gamedeveloper.com/business/clone-wars-the-five-most-important-cases-every-game-developer-should-know), [Lexology on Tetris v. Mino](https://www.lexology.com/library/detail.aspx?g=0be0efb0-f968-4e76-b85b-e6c83280e46a)) |
| Use their **name, trademarks, or trade dress**: "BitLife", "Bitizen", "Candywriter", ribbon/brand names, their logo style, "God Mode"-style branding tied to their look | Trademark/trade-dress and unfair-competition exposure; also your explicit requirement |
| **Decompile / reverse-engineer** the APK, strip DRM, or lift assets | Copyright + DMCA §1201 anti-circumvention risk independent of infringement |
| Reference them in your **store listing, marketing, screenshots, or support pages** ("BitLife-like", "Persian BitLife", comparison tables) | Your explicit requirement + comparative-marketing risk |

Key caution: *clean room* is a process, not a magic word — it works only if nothing protectable actually crosses the wall ([analysis of AI/game cloning law](https://sherafy.com/ai-game-cloning-copyright-law/)).

### 9.3 Clean-room development process (recommended)

1. **Feature inventory from public gameplay description** — use *this document* (factual description of gameplay) as the inspiration list. Do **not** use the game itself as a spec you screenshot or transcribe.
2. **Write an original design document** in Farsi/English owned by your team: systems you want (aging, stats, careers…), with **your own names, thresholds, formulas, and content**. Change the numbers and the flavor: e.g., different starting stat ranges, different ribbon/medal logic, your own achievement names.
3. **Author all content from scratch** — a Persian writing team (or you) writes thousands of original event cards in Farsi with Iranian/Persian-diaspora settings. **No translation of their strings, no paraphrase-close-to-original** — "substantial similarity" applies to text too.
4. **Original art direction** — pick a visual identity clearly distinct from theirs (they use flat emoji-ish icons + tombstone motif + green/blue bars). Consider e.g. Persian miniature-inspired motifs, calligraphic numerals, distinct palette, different screen composition, RTL layout.
5. **Implement from scratch** in your own repo — independent code, own architecture, own data format. Never import anything extracted from any BitLife APK.
6. **Independent QA pass:** side-by-side "would an ordinary observer call these the same game's look and feel?" — if yes, redesign UI before launch.

### 9.4 Hard rule for *this* repository

⚠️ This repo currently contains a **split third-party game APK** (`BL_part_00` … `BL_part_11`) and `BL_apk_full_analysis.md`. Treat all of it as **reference-only, off-limits material**:

- **No code, strings, resources, assets, configs, or package names** may be copied, translated, or adapted from it into your app.
- Keep the APK and its analysis **out of your app's repository entirely** (separate private storage at most; better: don't use them at all during development).
- Your app's repository must be buildable from a clean clone with **zero dependence** on those files.
- Decompile-free development is both a legal safeguard (DMCA §1201) and the only way the "independent creation" defense is clean.

### 9.5 IP-hygiene checklist (run before every release)

- [ ] `grep -riE "bitlife|bitizen|candywriter|stillfront|doglife|catlife"` across **code, resources, store metadata, privacy policy, screenshots** → must return **zero** matches.
- [ ] Same check in **reverse-translation**: no Farsi string that translates a recognizable BitLife phrase/ribbon/event.
- [ ] App **name, icon, and package id** cleared via trademark search (USPTO/EUIPO/IRAN TM — at minimum a Google search + Google Play search for conflicts).
- [ ] Store listing contains **no** comparison to any existing game; screenshots show only your own UI.
- [ ] No third-party logos, fonts without licenses, or stock assets with unclear provenance.
- [ ] Content is **originally authored** — keep writer credits/changelogs as evidence of independent creation.
- [ ] Music/SFX licensed or generated in-house.
- [ ] If AI-assisted: human-rewrite pass so output isn't a close reproduction of any game text; keep prompts/prompts' outputs out of the repo if they referenced competitor material.
- [ ] Consider an IP counsel review before the public launch (one-hour review is cheap insurance).

### 9.6 Making it *Persian* and genuinely distinct (product ideas)

The strongest strategy: **compete on identity, not on imitation.**

- **Setting:** Iran/Persian world — Tehran, Isfahan, Shiraz, Mashhad, Tabriz, northern coast, Kurdish/Khuzestani/Baluchi regions; emigration paths to Canada, Germany, Turkey, UAE, USA.
- **Calendar:** **Solar Hijri (Shamsi) dates** everywhere — age-ups, seasons (Nowruz, Yalda, Tirgan events), Persian months. This alone makes it feel completely different.
- **Careers with local flavor:** bazaar trade, saffron/fig/pistachio farming, tech startups (local fintech), medicine, film (Iranian cinema homage — write original stories), poetry/saffragari, carpet weaving, esports, oil industry, teaching, army service as a mechanic, hygienic/food industries — plus international paths.
- **Culture systems:** Nowruz (Haft-sin, gifts → happiness), Yalda night, weddings (soodeh/mehmooneh costs, extended family dynamics), khastegari (formal proposal) dating path, tarof-inspired social-choice events (politeness mechanics = your own "karma"), ghesmat (fate) events, Persian poetry easter eggs using **public-domain classical poets** (Hafez/Ferdowsi/Rumi — poems themselves are public domain; translations must be yours or licensed).
- **Distinct mechanics (yours):** e.g. a "Honar/Art" stat, a "Oqoof/Community standing" bar, family-reputation system across generations, bazaar price fluctuations, a Persian-cat companion system (culturally iconic), your own medal instead of "ribbons."
- **Tone:** Iranian humor and satire written by native writers — this is your moat; their content cannot be translated into it.
- **Monetization (own naming):** free + ads, one-time premium (e.g., "Kamyab" membership), character editor pack, story-expansion packs, seasonal Nowruz passes — keep naming and iconography yours.
- **Tech (suggestions):** Kotlin + Jetpack Compose (RTL-first), Room/SQLite saves, **data-driven event system** (JSON/YAML event cards authored by writers — thousands, versioned in git), WorkManager for daily rewards, Play Games achievements, IARC rating via Play Console, CI job that runs the forbidden-token grep (9.5) on every push.
- **Rating:** fill the IARC questionnaire honestly (if you include crime/dating themes, expect 16+/18+); local Iranian stores (Café Bazaar, Myket) have their own content guidelines — keep content compliant with local norms if you distribute there; Google Play for the global Persian diaspora.

### 9.7 Suggested feature-parity map (mechanics OK to mirror — expression must be yours)

| Genre mechanic (idea — free to use) | Your original expression (must be yours) |
|---|---|
| Age-up button advancing time | Your own UI concept, icon, label, optional 6-month toggle |
| Four fluctuating stat bars | Your own stat set/names/colors/starting ranges |
| Event cards with choices | Thousands of **originally written Farsi** events, your own humor |
| Education → career ladder | Your own job list incl. Iranian careers, own interview format |
| Relationships/marriage/children | Your own systems (khastegari, tarof, family reputation) |
| Crime → prison → escape | Own crime list, own mini-game design (don't replicate their grid/guard behavior exactly — design your own) |
| Money/assets/pets | Own catalogs, own economy numbers |
| Ribbons/medals at death | Own medal system, own names & conditions |
| Generations/inheritance | Own rules (taxes, heirlooms → your own "yadgari" items) |
| Challenges/seasons | Own seasonal content (Nowruz season, etc.) |
| Ads + one-time IAPs | Own product names, prices, store metadata |

---

## Sources

**Official / primary**
- BitLife official site — https://bitlifeapp.com/ (incl. What's New: Vampire Mode, Ultimate Fighter Mode)
- Candywriter about page — https://candywriter.com/about/
- Apple App Store listing (US) — https://apps.apple.com/us/app/bitlife-life-simulator/id1374403536
- Google Play listing — https://play.google.com/store/apps/details?id=com.candywriter.bitlife
- Stillfront acquisition release — https://www.stillfront.com/en/stillfront-group-acquires-candywriter-llc-and-discloses-updated-pro-forma-figures-for-2019/
- Stillfront investor deck (Apr 2020) — https://mb.cision.com/Main/17840/3095736/1235177.pdf

**Business press**
- GamesIndustry.biz — acquisition — https://www.gamesindustry.biz/articles/2020-04-23-stillfront-group-acquires-casual-game-maker-candywriter-for-74-4-million
- Game Developer — acquisition — https://www.gamedeveloper.com/business/stillfront-group-acquires-casual-game-maker-candywriter-for-74-4-million
- TheGamingEconomy — acquisition — https://www.thegamingeconomy.exchangewire.com/2020/04/24/stillfront-group-acquires-candywriter-llc-transcend-fund-raises-usd50m/
- Medium deal analysis (multiples) — https://medium.com/@SEgames/stillfront-group-acquires-bitlife-developer-candywriter-92eb08532a5d

**Gameplay references (wikis / guides)**
- BitLife Fandom Wiki — Stats, Age, Karma, Death, Ribbons, Generations, Achievements, Activities, Bitizenship, God Mode, Social Media — https://bitlife-life-simulator.fandom.com/
- Destructoid — ribbon guide (Jun 2025) — https://www.destructoid.com/how-to-earn-every-ribbon-in-bitlife/
- HandWiki — Software:BitLife — https://handwiki.org/wiki/Software:BitLife
- Goodgame Studios — 72M lives/year data — https://goodgamestudios.com/blog/72-million-virtual-lives-in-one-year-bitlife-impresses-internationally/2022/11/25/
- Grokipedia page (cross-reference only) — https://grokipedia.com/page/BitLife_-_Life_Simulator

**Controversy / community record**
- r/HobbyDrama — Movie Star update & greed — https://www.reddit.com/r/HobbyDrama/comments/tbyjjl/video_games_bitlife_movie_star_update_greed/
- r/BitLifeApp — official dev statement on DogLife backlash — https://www.reddit.com/r/BitLifeApp/comments/qnk5w8/message_from_the_devs/
- r/SubredditDrama — DogLife reveal & ban wave — https://www.reddit.com/r/SubredditDrama/comments/pyygbo/
- r/bitlife — DogLife rating change thread — https://www.reddit.com/r/BitLifeApp/comments/qn475x/
- Analyst News (Jun 2026) — child-safety investigation — https://www.analystnews.org/posts/inside-bitlife-the-addictive-cartoon-app-where-kids-can-live-a-life-of-crime
- r/bitlife — 2026 localized-app shutdowns — https://www.reddit.com/r/bitlife/comments/1ulm21a/whats_going_on_bitlife/
- InstLife acquisition announcement (official account) — https://x.com/InstLifeGame

**Legal (for Part 9)**
- 17 U.S.C. §102(b) via ABA Landslide — videogame rules not copyrightable — https://www.americanbar.org/groups/intellectual_property_law/resources/landslide/archive/why-videogame-rules-are-not-expression-protected-copyright-law/
- FKKS — Games Law Summit journal (game-idea/title/method exclusion; Copyright Office quote) — https://fkks.com/uploads/news/Games-Law-Summit-Journal_Issue-1_2017.04.27_KANE.pdf
- GameDeveloper — Clone Wars: five key cases (Tetris/Mino, Triple Town/Yeti Town, Data East v. Epyx) — https://www.gamedeveloper.com/business/clone-wars-the-five-most-important-cases-every-game-developer-should-know
- Lexology — Tetris v. Xio (Mino) analysis — https://www.lexology.com/library/detail.aspx?g=0be0efb0-f968-4e76-b85b-e6c83280e46a
- Sherafy — AI/game cloning, decompilation & clean-room caveats — https://sherafy.com/ai-game-cloning-copyright-law/

---

*End of report. Not legal advice — for the Persian app launch, have an IP attorney do a one-time review of your build, store listing, and name.*
