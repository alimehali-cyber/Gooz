#!/usr/bin/env python3
"""Batch 02: Fight Club core files (Ageups, Coach, Compliment, Doping, Drug
Screening, Fight Betting, Fighters-Brawl, Fighting League, Healed, Hero
Becomes Fighter, Hookup Fan/ Fighter leftovers) -> fa.json.

Style per ali2000hos/persian-writing skill: colloquial written Persian game
tone, ZWNJ, Persian ی/ک, Persian digits in prose, ، ؟ punctuation, no em-dashes.
Engine placeholders byte-exact; <A/B/C> display variants translated inside with
segment count preserved; [..|..] and [//..] wrappers preserved.
"""
import json, os, sys

HERE = os.path.dirname(os.path.abspath(__file__))
CAT = os.path.join(HERE, '..', 'work', 'catalog.json')
P = 'datapack__'

A  = P + 'Fight Club Scenarios - Ageups.txt'
C  = P + 'Fight Club Scenarios - Coach.txt'
M  = P + 'Fight Club Scenarios - Compliment.txt'
D  = P + 'Fight Club Scenarios - Doping.txt'
S  = P + 'Fight Club Scenarios - Drug Screening.txt'
F  = P + 'Fight Club Scenarios - Fight Betting.txt'
B  = P + 'Fight Club Scenarios - Fighters - Brawl.txt'
L  = P + 'Fight Club Scenarios - Fighting League.txt'
H  = P + 'Fight Club Scenarios - Healed.txt'
G  = P + 'Fight Club Scenarios - Hero Becomes Fighter.txt'
FAN = P + 'Fight Club Scenarios - Hookup Fan.txt'
FIT = P + 'Fight Club Scenarios - Hookup Fighter.txt'

BATCH = [
    # ---- Ageups ----
    (A, 'Title', 0, '<animal>'),
    (A, 'Body', 0, '<circumstance-fighter>، <a> <animal> رو تو خیابون دیدی.<br><br>یه <random-person> که نگاه می‌کنه شرط می‌بنده نمی‌تونی باهاش درگیر بشی و ببری.<br><br>چی کار می‌کنی؟'),
    (A, 'EntryNarrative', 0, 'جلوی چشم جمعیت با <a> <animal> در رفتم.'),
    (A, 'BarGraphTitles', 0, '[خطر]'),
    (A, 'Title', 1, '<بگیرش/غرشنم رو بشنو/غرش تو جنگل>'),
    (A, 'Body', 1, 'به <a> <animal> تهاجم کردی.<br><br><اومد سمتت/دوید سراغت/یورش برد>!'),
    (A, 'Title', 2, '<من رئیسم/بی‌رقیب/چطور تونستم؟>'),
    (A, 'Body', 2, 'به سمتت چنگ انداخت، ولی با مهارت کامل از حملاتش جا خالی دادی.<br><br><animal> تسلیم شد و فرار کرد!'),
    (A, 'EntryNarrative', 2, 'نتونست با من هم‌قدم بشه، برای همین فرار کرد.<br><br><street-cred-gained> کردِ خیابون گرفتم.'),
    (A, 'TableTitles', 2, '[کردِ خیابانِ کسب‌شده]'),
    (A, 'Title', 3, '<شوخی کردم/بس کن!/درد داره!>'),
    (A, 'Body', 3, 'به <body-part-1>ت <attack-verb-1> کرد!<br><br>به <body-part-2>ت <attack-verb-2> کرد!'),
    (A, 'EntryNarrative', 3, 'حمله کرد! به <body-part-1>م <attack-verb-1> کرد!<br><br>به <body-part-2>م <attack-verb-2> کرد!'),
    (A, 'BarGraphTitles', 3, '[آسیب]'),
    (A, 'Title', 4, '<نخواست/ببخشید/بازم خشم طبیعت برنده شد>'),
    (A, 'Body', 4, 'از <animal> در رفتی.'),
    (A, 'EntryNarrative', 4, 'ازش فرار کردم.'),
    (A, 'Body', 5, '<person> نگرانت هست.<br><br><fighter-concern-string><br><br>چی کار می‌کنی؟'),
    (A, 'EntryNarrative', 5, '<fighter-concern-log>'),
    (A, 'ResultNarratives', 5, '[//<him/her> رو نادیده گرفتم.]'),
    (A, 'Title', 6, '<من که نمی‌ترسم/خوبم، قول می‌دم/یه روز بزرگ می‌شم>'),
    (A, 'Body', 6, 'به <him/her> اطمینان دادی که <بیشتر حواست باشه/می‌دونم چیکار می‌کنم/خوبم/همه‌چی رو زیر دارم/نگران نیستم>.'),
    (A, 'EntryNarrative', 6, 'به <him/her> اطمینان دادم.'),
    (A, 'Title', 7, '<ببخشید چی گفتی؟/داری بهم شک می‌کنی؟/یع چی؟!>'),
    (A, 'Body', 7, 'به‌خاطر <ابراز نگرانی درباره‌ی مسیر مبارزه‌ات/زیر سوال گذاشتن مهارت مبارزه‌ات/شک کردن به سفر لیگ مبارزات نهایی> به <him/her> <داد زدی/توهین کردی/عصبانی شدی/تحقیرش کردی/فریاد زدی/هلش دادی>.'),
    (A, 'EntryNarrative', 7, 'به <him/her> داد زدم.'),
    (A, 'Body', 8, '<person> بهت افتخار می‌کنه.<br><br><fighter-admiration-string><br><br>چی کار می‌کنی؟'),
    (A, 'EntryNarrative', 8, '<fighter-admiration-log>'),
    (A, 'Title', 9, 'ممنون، تلاش می‌کنم'),
    (A, 'Body', 9, 'به <person> بابت <his/her> حمایت تشکر کردی.'),
    (A, 'EntryNarrative', 9, 'به <him/her> تشکر کردم.'),
    (A, 'Title', 10, 'تو بهترینی'),
    (A, 'Body', 10, 'به <person> گفتی <compliment> چون از جدیتت تو مبارزه حمایت کرد.'),
    (A, 'EntryNarrative', 10, 'از <him/her> تعریف کردم.'),
    (A, 'Title', 11, 'عنوان قهرمانی'),
    (A, 'Body', 11, 'مسئولین لیگ مبارزات نهایی بهت اخطار دادن چون پارسال عنوانت رو دفاع نکردی.<br><br>اگه امسال دفاعش نکنی، از دستش می‌دی و افت رتبه‌ی سنگینی می‌خوری.'),
    (A, 'EntryNarrative', 11, 'لیگ مبارزات نهایی بهم خبر داد اگه امسال عنوانم رو دفاع نکنم، ازش می‌گذرم.'),
    (A, 'Title', 12, 'عنوان رو باختی'),
    (A, 'Body', 12, 'چون عنوانت رو دفاع نکردی، لیگ مبارزات نهایی عنوان «مبارز نهایی» رو ازت گرفت.<br><br>به مقام ششم لیگ تنزل پیدا کردی.'),
    (A, 'EntryNarrative', 12, 'عنوانم رو به‌عنوان قهرمان لیگ مبارزات نهایی باختم چون دو سال دفاعش نکردم.'),
    # ---- Coach ----
    (C, 'ExteriorTitle', 0, 'مربی مبارزه'),
    (C, 'TableTitles', 0, '[نسبت|سن|سال‌ها تجربه|سال‌ها همراهی با تو]'),
    (C, 'BarGraphTitles', 0, '[نسبت|کیفیت]'),
    (C, 'Title', 1, 'مربی جدید'),
    (C, 'Body', 1, 'یه <coach-gender-descriptor> به اسم <coach-name> پیشنهاد داده مربی مبارزه‌ی جدیدت بشه.<br><br><coach-quality-color>'),
    (C, 'TableTitles', 1, '[هزینه|مانده فعلی]'),
    (C, 'BarGraphTitles', 1, '[کیفیت]'),
    (C, 'Body', 2, 'امروز یه مربی مبارزه‌ی جدید استخدام کن!'),
    (C, 'BarGraphTitles', 2, '[کیفیت مربی فعلی]'),
    (C, 'Title', 3, 'سلام؟ کسی هست؟'),
    (C, 'Body', 3, 'کس دیگه‌ای حوصله‌ی مربی‌شدن تو رو نداره.<br><br>سال دیگه سر بزن.'),
    (C, 'Title', 4, 'جیب خالی'),
    (C, 'Body', 4, 'کردِ خیابون کافی برای استخدام مربی جدید نداری.<br><br>یه کم که دستت اومد برگرد.'),
    (C, 'Title', 5, 'خوش اومدی به تیم'),
    (C, 'Body', 5, '<coach-name> حالا مربی مبارزه‌ی توئه.'),
    (C, 'EntryNarrative', 5, 'یه مربی مبارزه‌ی جدید به اسم <coach-name> با <coach-cost> کردِ خیابون استخدام کردم.'),
    (C, 'Body', 6, 'مربیت، <previous-coach-name> مرد.<br><br>یه <coach-gender-descriptor> به اسم <coach-name> قبول کرد از این به بعد مربیت کنه.'),
    (C, 'EntryNarrative', 6, '<coach-name> بعد از مرگ مربی قبلی‌م مربی مبارزه‌م شد.'),
    # ---- Compliment ----
    (M, 'Title', 0, '<هوادار شماره یکم/چه لطیفی/آخی تو>'),
    (M, 'Body', 0, '<compliment-outbound>'),
    (M, 'EntryNarrative', 0, '<compliment-outbound-narrative>'),
    (M, 'Title', 1, '<منم همین‌طور/حسش رو دارم/تو هم همین‌طور>'),
    (M, 'Body', 1, '<compliment-inbound>'),
    (M, 'EntryNarrative', 1, '<compliment-inbound-narrative>'),
    (M, 'Title', 2, '<رقابت داغ/این حس چیه؟/هوسِ خالص>'),
    (M, 'Body', 2, '<fighter> بعد از تعریف تو ازت، اعتماد به نفس گرفته!<br><br><his/her> مقاومت تو مسابقه‌ی بعدی مقابل <him/her> امسال بیشتر می‌شه.'),
    (M, 'EntryNarrative', 2, '<he/she> بعد از اینکه به <him/her> تعریف کردم اعتماد به نفس گرفت، یعنی تو مسابقه‌ی بعدی‌مون امسال شکستن <he/she> سخت‌تر می‌شه.'),
    (M, 'Body', 3, '<fighter> دل‌باختت شد!<br><br><his/her> قدرت تو مسابقه‌ی بعدی مقابل <him/her> امسال ضعیف‌تر می‌شه.'),
    (M, 'EntryNarrative', 3, '<he/she> بعد از اینکه به <him/her> تعریف کردم دیوانه‌ی من شد، یعنی تو مسابقه‌ی بعدی‌مون امسال <he/she> ضعیف‌تر می‌شه.'),
    (M, 'Body', 4, 'بعد از تعریف <fighter> تو، خودت اعتماد به نفس گرفتی!<br><br>تو مسابقه‌ی بعدی مقابل <him/her> امسال، مقاومتت بیشتر می‌شه.'),
    (M, 'EntryNarrative', 4, 'بعد از اینکه <he/she> ازم تعریف کرد اعتماد به نفس گرفتم، یعنی تو مسابقه‌ی بعدی‌مون امسال شکستنم برای <him/her> سخت‌تر می‌شه.'),
    (M, 'Body', 5, 'دل‌بافته‌ی <fighter> شدی!<br><br>تو مسابقه‌ی بعدی مقابل <him/her> امسال، قدرتت ضعیف‌تر می‌شه.'),
    (M, 'EntryNarrative', 5, 'بعد از تعریف <he/she> ازم دل‌باخت <him/her> شدم، یعنی تو مسابقه‌ی بعدی‌ام مقابل <him/her> امسال ضعیف‌ترم.'),
    # ---- Doping ----
    (D, 'Body', 0, 'امروز آمارت رو با یه دوز استروئید بو بده برای مسابقه‌ی بعدی!'),
    (D, 'TableTitles', 0, '[هزینه|مانده کردِ خیابون]'),
    (D, 'Title', 1, '<لوسی لوسی، سیبِ آبدار/دیگه دوزم رو زدم>'),
    (D, 'Body', 1, 'بیش از یه استروئید تو یه زمان نمی‌تونی بزنی.'),
    (D, 'Title', 2, '<کردا کجان؟/یکم کمه ها/جیب خالی، رگ خالی>'),
    (D, 'Body', 2, 'کردِ خیابون کافی برای خریدن استروئید نداری.'),
    (D, 'TableTitles', 2, '[هزینه|مانده کردِ خیابونت]'),
    (D, 'Body', 3, 'یه دوز <steroid-name> بزنی و یه جهش بزرگ در <boosted-attribute> به خودت بدی.<br><br>اثرش بعد از مسابقه‌ی بعدی از می‌ره.'),
    (D, 'EntryNarrative', 3, '<cost> کردِ خیابون خرج کردم برای یه دوز <steroid-name>.'),
    (D, 'TableTitles', 3, '[مانده کردِ خیابون]'),
    (D, 'BarGraphTitles', 3, '[<boosted-attribute-capitalized> قدیمی|<boosted-attribute-capitalized> جدید]'),
    (D, 'Body', 4, 'یه دوز <steroid-name> بزنی و جهش بزرگیه به همه‌ی آمارت بدی.<br><br>اثرش بعد از مسابقه‌ی بعدی از می‌ره.'),
    (D, 'Title', 5, 'عصبانیت استروئیدی'),
    (D, 'Body', 5, 'تو همین الان سر <person> داد زدی و <snippet>.<br><br><retort><br><br>چی کار می‌کنی؟'),
    (D, 'ExteriorTitle', 5, '<relationship>'),
    (D, 'EntryNarrative', 5, 'به <person> داد زدم و <snippet-narrative>.'),
    (D, 'Title', 6, 'یه کم وقت بده'),
    (D, 'Body', 6, 'به <person> بابت داد زدن به <him/her> عذرخواهی کردی.<br><br><He/She> گفت <he/she> فهمیده.'),
    (D, 'ResultNarratives', 6, 'به <person> بابت داد زدن به <him/her> عذرخواهی کردم.'),
    (D, 'Title', 7, '<چقدر جرئت؟!/ببخشید؟/به خرس انگشت نکن>'),
    (D, 'Body', 7, 'به <person> داد زدی چون جوابت داد.'),
    (D, 'Title', 8, 'کشش شیمیایی'),
    (D, 'Body', 8, 'بعد از استروئید زدن حالت تحریک شده.<br><br>صدای <a> <prostitute-type> رو می‌شنوی که تو خیابون صدات می‌کنه.<br><br>چی کار می‌کنی؟'),
    (D, 'ResultNarratives', 8, '[//بعد از دوپینگ با <steroid-name> دعوا کردم با <a> <prostitute-type> که تو خیابون سوت زد.]'),
    (D, 'Title', 9, '<ژوس ولِ شده/تحمل منو نداری/به دردات نمی‌خوره>'),
    (D, 'Body', 9, 'به <prostitute-type> داد زدی.<br><br><he/she> بهت <insult> گفت.'),
    (D, 'EntryNarrative', 9, 'بعد از دوپینگ با <steroid-name> به <a> <prostitute-type> که سوت زد داد زدم.'),
    (D, 'Title', 10, '<شیطون شیطنه/اوه لالا/بهتره یه دوش بگیری/عجیباً به‌صرفه>'),
    (D, 'Body', 10, 'با <prostitute-type> قرار گذاشتی.'),
    (D, 'EntryNarrative', 10, 'بعد از خوردن <steroid-name> تحریک شدم و با <a> <prostitute-type> که صدام کرد کار کردم.'),
    (D, 'BarGraphTitles', 10, '[لذت تو]'),
    (D, 'Body', 11, '<A> <fight-opponent-type> به اسم <fighter-name> مبارزه‌ت دید و داره متهمت می‌کنه به تقلب.<br><br><color><br><br>چی کار می‌کنی؟'),
    (D, 'ResultNarratives', 11, '[چالش کسی رو قبول کردم که تو مسابقه‌ی خیابونی بهم برچسب دوپینگ زد.//]'),
    (D, 'BarGraphTitles', 11, '[استقامت تو]'),
    (D, 'Title', 12, '<نزدیک بود/وااای/خداحافظ، عوضی>'),
    (D, 'Body', 12, 'از <him/her> فرار کردی.'),
    (D, 'EntryNarrative', 12, '<A> <fight-opponent-type> بعد از شک به دوپینگم چالش داد ولی من فرار کردم.'),
    (D, 'Title', 13, '<برگرد/چرا فرار می‌کنی؟/گرفتمت>'),
    (D, 'Body', 13, 'خواستی از <him/her> فرار کنی ولی <he/she> رسیدت.'),
    (D, 'EntryNarrative', 13, '<a> <fight-opponent-type> بعد از شک به دوپینگم چالش داد و خواستم فرار کنم ولی نتونستم.'),
    # ---- Drug Screening ----
    (S, 'Title', 0, 'تست مواد'),
    (S, 'Body', 0, 'باید قبل از اجازه‌ی مبارزه نمونه‌ی ادرار بدی.<br><br>چی کار می‌کنی؟'),
    (S, 'EntryNarrative', 0, 'قبل از مسابقه خواستن نمونه‌ی ادرار بدم برای تست مواد.'),
    (S, 'Title', 1, '<گرفتمت/تقلب‌باز، تقلب‌باز/دمِ عمل دستگیر شدی>'),
    (S, 'Body', 1, 'متوجه دوپینگ شدی و امسال دیگه نمی‌تونی تو مسابقه‌های رسمی شرکت کنی.<br><br>از <hero-league-rank> هم به <hero-demoted-rank> تو لیگ افتادی.'),
    (S, 'EntryNarrative', 1, 'خودم رو بردم زیر تست و متهم شدم به مصرف <fight-drug>.<br>مسئولین لیگ امسال ممنوع‌المسابقم کردن و به <hero-demoted-rank> افتادم.'),
    (S, 'Body', 2, 'متوجه دوپینگ شدی و امسال دیگه نمی‌تونی تو مسابقه‌های رسمی شرکت کنی.'),
    (S, 'EntryNarrative', 2, 'خودم رو بردم زیر تست و متهم شدم به مصرف <fight-drug>.<br>مسئولین لیگ امسال ممنوع‌المسابقم کردن.'),
    (S, 'Title', 3, '<پاس شدی/شانسِ ادرار/همه‌چی پاکه>'),
    (S, 'Body', 3, 'تست مواد رو پاس کردی و اجازه داری با <fighter-name> مبارزه کنی.'),
    (S, 'EntryNarrative', 3, 'خودم رو بردم زیر تست و هیچ‌کس مواد مقوی تو ادرارم پیدا نکرد.'),
    (S, 'Title', 4, '<چرا فرار می‌کنی؟/پس نه؟/یکم مشکوکه>'),
    (S, 'Body', 4, 'مسابقه با <fighter-name> رو وا گذاشتی.'),
    (S, 'EntryNarrative', 4, 'انتخاب کردم از مسابقه بیرون بکشم به‌جای اینکه برم زیر تست.'),
    # ---- Fight Betting ----
    (F, 'Title', 0, 'شرط‌بندی مسابقه'),
    (F, 'Body', 0, 'برو مسابقه‌ی لیگ مبارزات نهایی و امروز روی نتیجه‌ش شرط ببند!'),
    (F, 'TableTitles', 0, '[بلیت]'),
    (F, 'Title', 1, 'جیبت خالیه'),
    (F, 'Body', 1, 'پول کافی برای رفتن به مسابقه‌ی لیگ مبارزات نهایی و شرط بستن نداری.'),
    (F, 'TableTitles', 1, '[هزینه|مانده بانک]'),
    (F, 'Title', 2, '<selected-fighter-a> ضد <selected-fighter-b>'),
    (F, 'Body', 2, 'این مسابقه‌ی لیگ مبارزات نهایی بین <selected-fighter-a> و <selected-fighter-b> هست.<br><br>شرط‌هاتون رو ببندین!'),
    (F, 'TableTitles', 2, '[مانده بانک|ضریب <selected-fighter-a>|ضریب <selected-fighter-b>]'),
    # ---- Fighters - Brawl ----
    (B, 'Body', 0, 'امروز یه مبارز خیابونی رو به دعوای خیابونی بکشون!'),
    (B, 'TableTitles', 0, '[سبک مبارزه‌ی تو|سطح تو]'),
    (B, 'Body', 1, 'امروز به <fighter> چالش مبارزه‌ی خیابونی بده!'),
    (B, 'TableTitles', 1, '[اسم|سبک مبارزه|سطح مبارز|پرداخت کردِ خیابون|پرداخت تجربه]'),
    (B, 'BarGraphTitles', 1, '[سختی]'),
    (B, 'Title', 2, '<یه سرگرمی پیدا کن/چقدر دعادوستی؟/آروم باش>'),
    (B, 'Body', 2, 'امسال کسی تو خیابون حوصله‌ی مبارزه با تو رو نداره.'),
    (B, 'Title', 3, '<حسش نیست/نه ممنون/امروز خسته‌ام>'),
    (B, 'Body', 3, '<fighter> الان حوصله‌ی دعوای با تو رو نداره.'),
    (B, 'Title', 4, '<مثل دونکی کنگ چسبیدم/خرابت می‌کنم/دینگ! دینگ! دینگ!>'),
    (B, 'Body', 4, '<fighter> چالشت رو قبول کرد و تو <at-fighting-location> قرار گذاشتین.'),
    (B, 'EntryNarrative', 4, 'به <fighter> چالش دعوای خیابونی دادم و <he/she> قبول کرد.<br><br>تو <at-fighting-location> همدیگه رو دیدیم.'),
    (B, 'Title', 5, '<شرم‌آور بود/بد محاسبه کردم/گرفتم>'),
    (B, 'Body', 5, '<brawl-lose-body>'),
    (B, 'EntryNarrative', 5, 'دعوای خیابونی با <fighter> رو باختم.'),
    (B, 'Title', 6, '<شرم‌آور بود/بد محاسبه کردم/گرفتم>'),
    (B, 'Title', 7, '<کی نوبتشه؟/رفتم بالا/ترکوندم>'),
    (B, 'Body', 7, '<brawl-win-body><br><br><fighter-xp-adjustment> امتیاز تجربه و <street-cred-adjustment> کردِ خیابون گرفتی.'),
    (B, 'EntryNarrative', 7, 'دعوای خیابونی با <fighter> رو بردم.<br><br><fighter-xp-adjustment> امتیاز تجربه و <street-cred-adjustment> کردِ خیابون گرفتی.'),
    (B, 'EntryNarrative', 9, 'اولین حریفم تو مسیرم برای مبارز نهایی شدن رو شکست دادم.<br><br><fighter-xp-adjustment> امتیاز تجربه گرفتم!'),
    (B, 'Body', 10, '<coach-fighting> داره نتیجه‌ی مسابقه‌ت رو بررسی می‌کنه.<br><br><coach-advice>.'),
    (B, 'EntryNarrative', 10, 'من و <fighting-coach> با هم هایلایت‌های مسابقه رو مرور کردیم.<br><coach-feedback-log-version>'),
    (B, 'TableTitles', 10, '[تجربه‌ی کسب‌شده|مجموع تجربه]'),
    (B, 'Title', 11, 'ارتقای سطح'),
    (B, 'Body', 11, 'حالا یه <hero-fighter-style> سطح <hero-fighter-level> شدی!<br><br><coach-fighting> بهت خبر می‌ده که آمارت حالا می‌تونه به ارتفاع‌های جدید برسه.<br><br>با هر برد کردِ خیابون بیشتری هم می‌گیری.'),
    (B, 'EntryNarrative', 11, 'سطحم رفت بالا و حالا یه <hero-fighter-style> سطح <hero-fighter-level> هستم.'),
    (B, 'Title', 12, 'ارتقای فن'),
    (B, 'Body', 12, '<old-fighting-move> ارتقا پیدا کرد و شد <fighting-move>!'),
    (B, 'EntryNarrative', 12, 'اون‌قدر از <old-fighting-move> استفاده کردم تا ارتقا پیدا کنه و بشه <fighting-move>.'),
    (B, 'TableTitles', 12, '[قدرت جدید|هزینه‌ی استقامت جدید|دقت جدید|ارتقا]'),
    # ---- Fighting League ----
    (L, 'TableTitles', 0, '[رتبه‌ی فعلی|رتبه‌ی پارسال|بردهای کل|باخت‌های کل|بردهای عنوان|دفاع‌های عنوان|سری برد فعلی|امتیاز تجربه]'),
    (L, 'Title', 1, 'کنفرانس خبری'),
    (L, 'Body', 1, 'تو کنفرانس خبری قبل از مسابقه، یه خبرنگار از <fighting-media-outlets> ازت سوال می‌پرسه:<br><br><fighting-press-conference-question><br><br>چی جواب می‌دی؟'),
    (L, 'EntryNarrative', 1, 'قبل از رویارویی با <fighter> فرصت صحبت با رسانه‌ها پیدا کردم. فکر کنم اثر گذاشتم.'),
    (L, 'Title', 2, '<حالا کلی انگیزه‌ام رفته/آماده‌ی رینگم/راند ۱>'),
    (L, 'Body', 2, 'حالا <random-buff> شدی! <random-stat>ت تو مسابقه‌ی پیش‌رو <stat-effect> می‌شه.'),
    (L, 'Title', 3, '<چی گفتی؟!/حالا جنگه/جونت به خطره>'),
    (L, 'Body', 3, '<fighter-name> بعد از کنفرانس خبری تو <random-buff> شد! <His/Her> <random-stat> تو مسابقه‌ی بعدی <stat-effect> می‌شه.'),
    (L, 'Title', 4, 'مسابقه‌فروشی'),
    (L, 'Body', 4, 'داری از رختکن به سمت سالن می‌ری که <random-person-indefinite> پیشنهاد پول می‌ده اگه قبول کنی مسابقه رو عمدی ببازی.<br><br>چی کار می‌کنی؟'),
    (L, 'ResultNarratives', 4, '[قبول کردم تو مسابقه عمدی ببازم چون <random-person-indefinite> به من <fighting-bribe-amount> پیشنهاد داد./]'),
    (L, 'TableTitles', 4, '[رتبه‌ی تو|پیشنهاد نقدی]'),
    (L, 'Title', 5, 'شب مسابقه'),
    (L, 'Body', 5, 'لیگ قرار گذاشته امسال تو <fighting-arena> با <fighter-name> مبارزه کنی.'),
    (L, 'ResultNarratives', 5, '[قبول کردم تو یه مسابقه‌ی رسمی لیگ مبارزات نهایی با <fighter> مبارزه کنم.//]'),
    (L, 'TableTitles', 5, '[رتبه‌ی تو|رتبه‌ی <His/Her>|جایزه‌ی نقدی برنده|جایزه‌ی نقدی بازنده|کردِ خیابون|امتیاز تجربه]'),
    (L, 'Title', 6, 'اسپانسر مسابقه'),
    (L, 'Body', 6, 'یه شرکت لوازم ورزشی پیشنهاد می‌ده اگه تو مسابقه‌ی پیش‌رو لوازمشون رو بپوشی.<br><br>پوشیدنش روی آمارت تو مسابقه اثر می‌ذاره.'),
    (L, 'ResultNarratives', 6, '[قبول کردم تو مسابقه لوازم <fighting-sponsorship-company> رو بپوشم چون به من <sponsorship-amount> پیشنهاد دادن./]'),
    (L, 'TableTitles', 6, '[شرکت|پیشنهاد|آمار افزایشی|آمار کاهشی]'),
    (L, 'Body', 7, '<coach-fighting> داره عملکردت تو مسابقه رو بررسی می‌کنه.<br><br><coach-fighting-feedback>'),
    (L, 'EntryNarrative', 7, 'من و <coach-fighting> با هم هایلایت‌های مسابقه رو مرور کردیم.<br><coach-feedback-log-version>'),
    (L, 'Title', 8, '<این دفعه در رفتی/واای واای/یه کم کتک خوردم>'),
    (L, 'Body', 8, 'مسئولین لیگ ضبط مسابقه رو بررسی کردن و فهمیدن عمدی نبختی.'),
    (L, 'EntryNarrative', 8, 'مسئولین لیگ ویدیوی مسابقه رو بررسی کردن و نتیجه گرفتن من عمدی نبختم.'),
    (L, 'Title', 9, 'کارت تمومه'),
    (L, 'Body', 9, 'تو مسابقه‌ی لیگ متوجه تقلبت شدن.<br><br>جریمه‌ی <fixed-fight-fee> گرفتی و حالا رتبه‌ت <hero-current-rank> شده.'),
    (L, 'EntryNarrative', 9, 'مسئولین لیگ ویدیوی مسابقه رو بررسی کردن و نتیجه گرفتن من مقصر تقلب هستم.<br>رتبه‌م تو لیگ افتاد به <hero-current-rank> و جریمه‌ی <fixed-fight-fee> پرداختم.'),
    (L, 'Title', 10, 'جشن تموم شد'),
    (L, 'Body', 10, 'لیگ مبارزات نهایی جات رو برای امسال قفل کرد.<br><br>تشویقت کردن سال دیگه دوباره امتحان کنی.'),
    (L, 'TableTitles', 10, '[رتبه]'),
    (L, 'Title', 11, 'می‌ترسی؟'),
    (L, 'Body', 11, 'مسئولین لیگ امسال از ساختن مسابقه بین تو و بقیه‌ی مبارزا خودداری کردن.'),
    (L, 'Title', 12, 'به کس نگو'),
    (L, 'Body', 12, '<fighting-dive-scenario>'),
    (L, 'EntryNarrative', 12, '<fighting-dive-scenario-log-version>'),
    (L, 'Body', 13, 'واسه‌ی عمدی باختن مسابقه، <fighting-bribe-amount> بهت دادن.'),
    (L, 'EntryNarrative', 13, 'به‌خاطر عمدی باختن مسابقه <fighting-bribe-amount> بهم دادن.'),
    (L, 'Body', 14, 'متهمی شدی که مسابقه رو عمدی باختی.<br><br>لیگ تهدید می‌کنه با افت رتبه و جریمه تنبیهت کنه.<br><br>چی کار می‌کنی؟'),
    (L, 'TableTitles', 14, '[رتبه‌ی فعلی|رتبه‌ی تنبیهی|جریمه]'),
    (L, 'Title', 15, 'سطحت نمی‌رسه'),
    (L, 'Body', 15, 'تا وقتی حداقل رتبه‌ی ۳ لیگ نبینی، نمی‌تونی عنوان <his/her> رو از <fighter-name> بگیری.'),
    (L, 'TableTitles', 15, '[رتبه‌ی فعلی]'),
    (L, 'Title', 16, 'یه بار و تمام'),
    (L, 'Body', 16, 'سالی فقط یه بار می‌تونی به قهرمان چالش بدی.'),
    (L, 'Body', 17, 'لیگ تشخیص داده صلاحیت داری با <fighter-name> مسابقه‌ی عنوان بدی.<br><br>این چالش رو فقط یه بار تو سال می‌تونی بدی.'),
    (L, 'ResultNarratives', 17, '[به <fighter> برای کمربند لیگ مبارزات نهایی چالش دادم و <he/she> قبول کرد./]'),
    (L, 'TableTitles', 17, '[رتبه‌ی تو|رتبه‌ی <His/Her>|جایزه‌ی نقدی برنده|کردِ خیابون|امتیاز تجربه]'),
    (L, 'Title', 18, '#اسپانسر'),
    (L, 'Body', 18, '<fighting-sponsorship-company> بهت <sponsorship-amount> داد برای اینکه تو مسابقه لوازمشون رو بپوشی.<br><br>چون بردی یه <sponsorship-bonus-amount> اضافه هم دادن!'),
    (L, 'EntryNarrative', 18, '<fighting-sponsorship-company> به‌خاطر پوشیدن لوازمشون تو مسابقه <sponsorship-amount> بهم داد.'),
    (L, 'Body', 19, '<fighting-sponsorship-company> بهت <sponsorship-amount> داد برای اینکه تو مسابقه لوازمشون رو بپوشی.'),
    (L, 'Title', 20, 'دینگ! دینگ! دینگ!'),
    (L, 'Body', 20, 'نتیجه‌ی مبارزه‌ات با <fighter-name>: <fight-result>.<br><br>به <hero-current-rank> تو لیگ منتقل شدی.'),
    (L, 'EntryNarrative', 20, 'نتیجه‌ی مسابقه با <fighter>: <fight-result> و رتبه‌م تو لیگ شد <hero-current-rank>.'),
    (L, 'Body', 21, 'تو مسابقه‌ی لیگ متوجه تقلبت شدن.<br><br>جریمه‌ی <fixed-fight-fee> پرداختی.'),
    (L, 'EntryNarrative', 21, 'مسئولین لیگ ویدیوی مسابقه رو بررسی کردن و نتیجه گرفتن من مقصر تقلب هستم.<br>جریمه‌ی <fixed-fight-fee> پرداختم.'),
    (L, 'Body', 22, 'متهمی شدی که مسابقه رو عمدی باختی.<br><br>لیگ تهدید می‌کنه با جریمه تنبیهت کنه.<br><br>چی کار می‌کنی؟'),
    (L, 'TableTitles', 22, '[جریمه]'),
    (L, 'Body', 23, 'لیگ قرار گذاشته عنوانت رو مقابل <fighter-name> تو <fighting-arena> دفاع کنی.'),
    (L, 'Title', 24, 'این‌طور که نمی‌شه'),
    (L, 'Body', 24, 'فقط می‌تونی به سه رتبه‌ی بالای لیگ چالش بدی، قهرمان.<br><br>همه دوست دارن مسابقه‌ی منصفانه ببینن.'),
    # ---- Healed ----
    (H, 'Body', 0, 'دیگه از <fighting-injury-type> رنج نمی‌بری.<br><br>آمارت برگشت به حالت عادی.'),
    (H, 'EntryNarrative', 0, 'دیگه از <fighting-injury-type> رنج نمی‌برم.'),
    # ---- Hero Becomes Fighter ----
    (G, 'Title', 0, 'باشگاه <fighter-style>'),
    (G, 'Body', 0, 'امروز عضو لیگ مبارزات نهایی به‌عنوان یه <fighter-type> شو!<br><br><fighting-style-color-data>'),
    (G, 'ConfirmationString', 0, '[مطمئنی می‌خوای به‌عنوان <fighter-type> ثبت‌نام کنی؟<br><br>بعداً نمی‌تونی عوضش کنی./]'),
    (G, 'TableTitles', 0, '[حرکت‌های ویژه]'),
    (G, 'Title', 1, 'مبارز جدید'),
    (G, 'Body', 1, 'یه باشگاه مبارزه‌ای ثبت‌نام کردی و یه <fighter-type> شدی!<br><br>یه مربی خصوصی به اسم <coach-name> قبول کرد مربیت کنه. <He/She> یه مشت حرکت که هر <fighter-type>ی باید بلد باشه، یادت داد.'),
    (G, 'EntryNarrative', 1, 'تو لیگ مبارزات نهایی یه <fighter-type> شدم.'),
    # ---- Hookup Fan (leftover rows) ----
    (FAN, 'Body', 5, 'با <person-name> دیگه داغونه و ذهنت درگیر رابطه‌ی ایمنه.<br><br><He/She> می‌گه ضدبارداری رو شروع کرده.'),
    (FAN, 'Body', 6, 'با <person-name> دیگه داغونه و ذهنت درگیر رابطه‌ی ایمنه.'),
    (FAN, 'Body', 7, 'با <person-name> دیگه داغونه و ذهنت درگیر رابطه‌ی ایمنه.<br><br>کاندوم نیست ولی <he/she> می‌گه ضدبارداری رو شروع کرده.'),
    (FAN, 'Body', 8, 'با <person-name> دیگه داغونه و ذهنت درگیر رابطه‌ی ایمنه.<br><br>کاندوم نیست.'),
    # ---- Hookup Fighter ----
    (FIT, 'Title', 0, '<من مبارزم نه عاشق/اینجا داغی نیست ها/شوق کجاست؟/آسیب روحی>'),
    (FIT, 'Body', 0, 'خواستی با <person> کار کنی ولی <he/she> رد کرد.'),
    (FIT, 'EntryNarrative', 0, 'خواستمو با <person> بکشم ولی <he/she> رد کرد.'),
    (FIT, 'Body', 1, 'با <person> کار کردی.'),
    (FIT, 'EntryNarrative', 1, 'با <person> کار کردم!'),
    (FIT, 'Body', 2, 'امروز تلاش کن با <person> کار کنی!'),
    (FIT, 'TableTitles', 2, '[اسم|جنسیت|سن|گرایش|شغل|وضعیت تأهل]'),
    (FIT, 'BarGraphTitles', 2, '[جذابیت]'),
    (FIT, 'TableTitles', 3, '[اسم|جنسیت|سن|گرایش|زادگاه|شغل|وضعیت تأهل]'),
    (FIT, 'Body', 4, 'با <person> دیگه داغونه و ذهنت درگیر رابطه‌ی ایمنه.<br><br>قشنگ پیداس که <person> پایین‌ها یه دیوانه‌بازی راه انداخته.'),
    (FIT, 'EntryNarrative', 4, 'تصمیم گرفتم یه رابطه‌ی یک‌شبه با <person> داشته باشم.'),
    (FIT, 'Body', 5, 'با <person> دیگه داغونه و ذهنت درگیر رابطه‌ی ایمنه.<br><br>کاندوم نیست و قشنگ پیداس که <person> پایین‌ها یه دیوانه‌بازی راه انداخته.'),
    (FIT, 'Body', 6, 'با <person> دیگه داغونه و ذهنت درگیر رابطه‌ی ایمنه.<br><br><person> می‌گه ضدبارداری رو شروع کرده.'),
    (FIT, 'Body', 7, 'با <person> دیگه داغونه و ذهنت درگیر رابطه‌ی ایمنه.'),
    (FIT, 'Body', 8, 'با <person> دیگه داغونه و ذهنت درگیر رابطه‌ی ایمنه.<br><br>کاندوم نیست ولی <person> می‌گه ضدبارداری رو شروع کرده.'),
    (FIT, 'Body', 9, 'با <person> دیگه داغونه و ذهنت درگیر رابطه‌ی ایمنه.<br><br>کاندوم نیست.'),
    (FIT, 'Body', 18, 'بعد از قرارِ نیمه‌شبی با <person> حسابی پرانرژی شدی!<br><br>تو مسابقه‌ی بعدی مقابل <him/her> امسال، زور و استقامتت بیشتر می‌شه.'),
    (FIT, 'EntryNarrative', 18, 'بعد از کار کردن با <him/her> حسابی پرانرژی شدم، یعنی زور و استقامتم تو مسابقه‌ی بعدی‌مون امسال بیشتر می‌شه.'),
    (FIT, 'Body', 19, 'بعد از قرارِ نیمه‌شبی با <person> حسابی بی‌رمق شدی!<br><br>تو مسابقه‌ی بعدی مقابل <him/her> امسال، نیرویت کمتر می‌شه.'),
    (FIT, 'EntryNarrative', 19, 'بعد از کار کردن با <him/her> حسابی بی‌رمق شدم، یعنی نیرویم تو مسابقه‌ی بعدی‌مون امسال کمتر می‌شه.'),
    (FIT, 'EntryNarrative', 20, '<he/she> بعد از کار کردن با من حسابی پرانرژی شد، یعنی زور و استقامت <his/her> تو مسابقه‌ی بعدی‌مون امسال بیشتر می‌شه.'),
    (FIT, 'EntryNarrative', 21, '<he/she> بعد از کار کردن با من حسابی بی‌رمق شد، یعنی نیروی <his/her> تو مسابقه‌ی بعدی‌مون امسال کمتر می‌شه.'),
    (FIT, 'Body', 24, 'یه رابطه‌ی یک‌شبه با <person> داشتی.<br><br>اما به‌موقع بیرون نکشیدی.'),
    (FIT, 'Body', 25, ' با <person> یه رابطه‌ی یک‌شبه داشتی.<br><br>و <him/her> رو با <std> مریض کردی.'),
    (FIT, 'EntryNarrative', 25, 'با <person> کار کردم!<br><br>و <him/her> رو با <std> مریض کردم.'),
]

def main():
    cat = json.load(open(CAT, encoding='utf-8'))
    loc2src = {}
    for s in cat['strings']:
        for w in s['where']:
            parts = w.split('::')
            if len(parts) == 4:
                loc2src[(parts[0], parts[2], int(parts[3]))] = s['src']
    fa_path = os.path.join(HERE, 'fa.json')
    fa = json.load(open(fa_path, encoding='utf-8')) if os.path.exists(fa_path) else {}
    miss = []
    for fn, col, row, fa_text in BATCH:
        key = (fn, col, row)
        if key not in loc2src:
            miss.append(key)
            continue
        fa[loc2src[key]] = fa_text
    if miss:
        print('LOCATOR MISMATCH:', miss)
        sys.exit(1)
    json.dump(fa, open(fa_path, 'w', encoding='utf-8'), ensure_ascii=False, indent=1)
    print('fa.json now: %d translations, %d chars' % (len(fa), sum(len(v) for v in fa.values())))

if __name__ == '__main__':
    main()
