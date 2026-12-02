#!/usr/bin/env python3
"""Batch 01: Birthday Invite + Fight Club/Hookup Fan scenario text -> fa.json.

Registers (file, column, row) against modding/work/catalog.json so the English
side is byte-exact, then writes modding/translations/fa.json {source: persian}.
Style: colloquial written Persian (game tone) per the ali2000hos/persian-writing
skill: ZWNJ (نیم‌فاصله), Persian ی/ک, Persian digits in prose, ، ؛ ؟ punctuation,
no em-dashes; engine placeholders (<person-name>, <br>, <he/she>, …) preserved
byte-exact; <A/B/C> display-variant tokens translated inside, segments kept.
"""
import json, os, sys

HERE = os.path.dirname(os.path.abspath(__file__))
CAT = os.path.join(HERE, '..', 'work', 'catalog.json')

A = 'datapack__Birthday Invite Scenarios - Promotion.txt'
B = 'datapack__Fight Club Scenarios - Hookup Fan.txt'

BATCH = [
    (A, 'Title', 0, 'تولدت مبارک، بیت‌لایف!'),
    (A, 'Body', 0,
     'بیت‌لایف هشت سالشه و امسال رو پرزرق‌وبرق جشن می‌گیریم!<br><br> '
     'هشت نفر از دوستاتو دعوت کن تا ۸۸۸ دلار جایزه ببری!<br><br> '
     'میای کمکمون کنی جشن بگیریم؟'),
    (A, 'ExteriorTitle', 0, 'تولد بیت‌لایف'),

    (B, 'Title', 0, '<چقدر جرئت پری؟!/من جنگجوام، عاشق نه/انگشتم خالیه، بستم هم خالی>'),
    (B, 'Body', 0,
     'می‌خواستی با <person-name>، یه هوادار که <snippet>، بپیچی.'
     '<br><br>اما <He/She> پیشنهادت رو رد کرد!'),
    (B, 'EntryNarrative', 0, 'سعی کردم با <person-name>، یه هوادار، کار کنم ولی <he/she> قبول نکرد.'),
    (B, 'Title', 1, '<فقط برای این شب/دوستِ دست‌دراز/بدون تعهد/دوستای دیوونه/با منفعت>'),
    (B, 'Body', 1, 'با <person-name>، یه هوادار، کار کردی.'),
    (B, 'EntryNarrative', 1, 'با <person-name>، یه هوادار، کار کردم!'),
    (B, 'BarGraphTitles', 1, '[لذت تو|<His/Her> لذت]'),
    (B, 'Title', 2, '<یه جنگجو و یه عاشیق/کشتی گرفتنِ نیمه‌شب/این حرکات آتیشیه>'),
    (B, 'Body', 2,
     'می‌خواستی با <person-name>، یه هوادار که <snippet>، بپیچی.'
     '<br><br>اما <He/She> پیشنهادت رو قبول کرد!'),
    (B, 'Title', 3, 'یه شب تا صبح'),
    (B, 'Body', 3,
     'با <person-name> دیگه داغونه و ذهنت درگیر رابطه‌ی ایمنه.'
     '<br><br>قشنگ پیداس که <he/she> پایین‌ها یه دیوانه‌بازی راه انداخته.'),
    (B, 'EntryNarrative', 3, 'تصمیم گرفتم یه رابطه‌ی یک‌شبه با <person-name>، یه هوادار، داشته باشم.'),
    (B, 'Body', 4,
     'با <person-name> دیگه داغونه و ذهنت درگیر رابطه‌ی ایمنه.'
     '<br><br>کاندومی نیست و قشنگ پیداس که <he/she> پایین‌ها یه دیوانه‌بازی راه انداخته.'),
    (B, 'Body', 17,
     'بعد از قرارِ نیمه‌شبی با <person-name> حسابی پرانرژی شدی!'
     '<br><br>تو مسابقه‌ی بعدی مقابل <him/her> امسال، زور و استقامتت بیشتر می‌شه.'),
    (B, 'Body', 18,
     'بعد از قرارِ نیمه‌شبی با هوادارت حسابی بی‌رمق شدی!'
     '<br><br>تو مسابقه‌ی بعدی مقابل <him/her> امسال، نیرویت کمتر می‌شه.'),
    (B, 'Body', 19,
     '<person> بعد از قرارِ نیمه‌شبی با تو حسابی پرانرژی شد!'
     '<br><br><his/her> زور و استقامتش تو مسابقه‌ی بعدی مقابل <him/her> امسال بیشتر می‌شه.'),
    (B, 'Body', 20,
     '<person> بعد از قرارِ نیمه‌شبی با تو حسابی بی‌رمق شد!'
     '<br><br><his/her> نیرویش تو مسابقه‌ی بعدی مقابل <him/her> امسال کمتر می‌شه.'),
    (B, 'Title', 17, '<ترمیمِ سکسی/آتیش زیر هیزم/حواست به کمرهای ولگرد>'),
    (B, 'Title', 18, '<حالم خوش نیست/اون‌طور که باید نشد/دیگه رابطه‌ام کنسله>'),
    (B, 'Title', 21, 'یه بار دیگه فکر کنم...'),
    (B, 'Body', 21, 'بلندی و رفتی.<br><br>اما <he/she> تو رو <insult> خوند.'),
    (B, 'EntryNarrative', 21, 'نظرم عوض شد چون کاندوم نبود.'),
    (B, 'Body', 22, 'بلندی و رفتی.<br><br>اما <he/she> به تصمیمت احترام گذاشت.'),
    (B, 'EntryNarrative', 22, 'نظرم عوض شد.'),
    (B, 'Body', 23, 'یه رابطه‌ی یک‌شبه با <person-name> داشتی.<br><br>اما به‌موقع بیرون نکشیدی.'),
    (B, 'Body', 24, 'یه رابطه‌ی یک‌شبه با <person-name> داشتی.<br><br>و <him/her> رو با <std> مریض کردی.'),
    (B, 'EntryNarrative', 24,
     'با <person-name>، یه هوادار، کار کردم!<br><br>و <him/her> رو با <std> مریض کردم.'),
]

def main():
    cat = json.load(open(CAT, encoding='utf-8'))
    loc2src = {}
    for s in cat['strings']:
        for w in s['where']:
            parts = w.split('::')
            if len(parts) == 4:
                loc2src[(parts[0], parts[2], int(parts[3]))] = s['src']
    fa = {}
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
    out = os.path.join(HERE, 'fa.json')
    json.dump(fa, open(out, 'w', encoding='utf-8'), ensure_ascii=False, indent=1)
    print('fa.json: %d translations, %d chars' % (len(fa), sum(len(v) for v in fa.values())))

if __name__ == '__main__':
    main()
