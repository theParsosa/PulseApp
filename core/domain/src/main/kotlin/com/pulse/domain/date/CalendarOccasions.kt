package com.pulse.domain.date

import java.time.LocalDate

enum class OccasionCategory(val labelFa: String) {
    IRAN_NATIONAL_ANCIENT("ملی و ایران باستان"),
    RELIGIOUS("مذهبی"),
    WORLD_FAMOUS("مناسبت‌های جهانی"),
    ON_THIS_DAY_BIO("در این روز (تولد و درگذشت)"),
}

data class CalendarOccasion(
    val title: String,
    val subtitle: String = "",
    val category: OccasionCategory,
    val isHoliday: Boolean = false,
)

object CalendarOccasions {

    fun occasionsOn(
        date: LocalDate,
        enabledCategories: Set<OccasionCategory> = OccasionCategory.entries.toSet(),
    ): List<CalendarOccasion> {
        val jalali = JalaliCalendar.fromLocalDate(date)
        val hijri = HijriCalendar.fromLocalDate(date)
        val gKey = date.monthValue to date.dayOfMonth
        val jKey = jalali.month to jalali.day
        val hKey = hijri.month to hijri.day

        return buildList {
            if (OccasionCategory.IRAN_NATIONAL_ANCIENT in enabledCategories) {
                IRAN_SOLAR_EVENTS[jKey]?.forEach { add(it) }
            }
            if (OccasionCategory.RELIGIOUS in enabledCategories) {
                HIJRI_RELIGIOUS_EVENTS[hKey]?.forEach { add(it) }
            }
            if (OccasionCategory.WORLD_FAMOUS in enabledCategories) {
                WORLD_GREGORIAN_EVENTS[gKey]?.forEach { add(it) }
                if (date.dayOfYear == 256) {
                    add(
                        CalendarOccasion(
                            title = "روز جهانی برنامه‌نویس",
                            subtitle = "روز ۲۵۶ام سال (۲ به توان ۸)",
                            category = OccasionCategory.WORLD_FAMOUS,
                        ),
                    )
                }
            }
            if (OccasionCategory.ON_THIS_DAY_BIO in enabledCategories) {
                ON_THIS_DAY_JALALI[jKey]?.forEach { add(it) }
                ON_THIS_DAY_GREGORIAN[gKey]?.forEach { add(it) }
            }
        }
    }

    private fun iran(title: String, subtitle: String = "", holiday: Boolean = false) =
        CalendarOccasion(title, subtitle, OccasionCategory.IRAN_NATIONAL_ANCIENT, holiday)

    private fun rel(title: String, subtitle: String = "", holiday: Boolean = false) =
        CalendarOccasion(title, subtitle, OccasionCategory.RELIGIOUS, holiday)

    private fun world(title: String, subtitle: String = "") =
        CalendarOccasion(title, subtitle, OccasionCategory.WORLD_FAMOUS, false)

    private fun bio(title: String, subtitle: String = "") =
        CalendarOccasion(title, subtitle, OccasionCategory.ON_THIS_DAY_BIO, false)

    private val IRAN_SOLAR_EVENTS: Map<Pair<Int, Int>, List<CalendarOccasion>> = mapOf(
        (1 to 1) to listOf(iran("جشن نوروز", "آغاز سال نو و بهار", holiday = true)),
        (1 to 2) to listOf(iran("عید نوروز", holiday = true)),
        (1 to 3) to listOf(iran("عید نوروز", holiday = true)),
        (1 to 4) to listOf(iran("عید نوروز", holiday = true)),
        (1 to 6) to listOf(iran("روز امید و شادباش‌نویسی", "زایش زرتشت (ایران باستان)")),
        (1 to 10) to listOf(iran("جشن آبانگاه", "ایران باستان")),
        (1 to 12) to listOf(iran("روز جمهوری اسلامی", holiday = true)),
        (1 to 13) to listOf(iran("جشن سیزده‌بدر (روز طبیعت)", "ایران باستان", holiday = true)),
        (1 to 17) to listOf(iran("جشن سروشگان", "ایران باستان")),
        (1 to 19) to listOf(iran("جشن فروردینگان", "ایران باستان")),
        (1 to 20) to listOf(iran("روز ملی فناوری هسته‌ای")),
        (1 to 25) to listOf(iran("روز بزرگداشت عطار نیشابوری", "ادبیات پارسی")),
        (1 to 29) to listOf(iran("روز ارتش جمهوری اسلامی ایران")),
        (1 to 30) to listOf(iran("روز علوم آزمایشگاهی")),
        (2 to 1) to listOf(iran("روز بزرگداشت سعدی", "ادبیات پارسی")),
        (2 to 2) to listOf(iran("جشن گیاه‌آوری", "روز زمین پاک در ایران")),
        (2 to 3) to listOf(iran("جشن اردیبهشتگان", "روز بزرگداشت شیخ بهایی و معماری")),
        (2 to 9) to listOf(iran("روز ملی روان‌شناس و مشاور")),
        (2 to 10) to listOf(iran("روز ملی خلیج فارس", "جشن چهلم نوروز")),
        (2 to 12) to listOf(iran("روز معلم")),
        (2 to 15) to listOf(iran("روز شیراز")),
        (2 to 25) to listOf(iran("روز بزرگداشت فردوسی", "پاسداشت زبان فارسی")),
        (2 to 27) to listOf(iran("روز ارتباطات و روابط عمومی")),
        (2 to 28) to listOf(iran("روز بزرگداشت حکیم عمر خیام")),
        (2 to 31) to listOf(iran("روز ملی جمعیت")),
        (3 to 1) to listOf(iran("روز بزرگداشت ملاصدرا", "روز بهره‌وری و صرفه‌جویی")),
        (3 to 3) to listOf(iran("فتح خرمشهر", "روز مقاومت، ایثار و پیروزی")),
        (3 to 4) to listOf(iran("روز دزفول")),
        (3 to 6) to listOf(iran("جشن خردادگان", "ایران باستان")),
        (3 to 14) to listOf(iran("رحلت امام خمینی", holiday = true)),
        (3 to 15) to listOf(iran("قیام ۱۵ خرداد", holiday = true)),
        (3 to 27) to listOf(iran("روز جهاد کشاورزی")),
        (4 to 1) to listOf(iran("جشن آب‌پاشونک", "آغاز تابستان و روز ملی اصناف")),
        (4 to 7) to listOf(iran("روز قوه قضاییه")),
        (4 to 10) to listOf(iran("روز صنعت و معدن")),
        (4 to 13) to listOf(iran("جشن تیرگان", "جشن آب و بزرگداشت آرش کمانگیر")),
        (4 to 14) to listOf(iran("روز قلم")),
        (4 to 18) to listOf(iran("روز ادبیات کودکان و نوجوانان")),
        (4 to 22) to listOf(iran("روز ملی فناوری اطلاعات", "زادروز خوارزمی")),
        (4 to 25) to listOf(iran("روز بهزیستی و تأمین اجتماعی")),
        (5 to 7) to listOf(iran("جشن امردادگان", "ایران باستان")),
        (5 to 8) to listOf(iran("روز بزرگداشت شیخ شهاب‌الدین سهروردی")),
        (5 to 10) to listOf(iran("جشن چله تابستان", "ایران باستان")),
        (5 to 14) to listOf(iran("سالروز صدور فرمان مشروطیت")),
        (5 to 17) to listOf(iran("روز خبرنگار")),
        (6 to 1) to listOf(iran("روز پزشک", "بزرگداشت ابوعلی‌سینا")),
        (6 to 4) to listOf(iran("جشن شهریورگان", "روز کارمند")),
        (6 to 5) to listOf(iran("روز داروسازی", "بزرگداشت محمد زکریای رازی")),
        (6 to 11) to listOf(iran("روز ملی صنعت چاپ")),
        (6 to 13) to listOf(iran("روز بزرگداشت ابوریحان بیرونی", "روز تعاون")),
        (6 to 21) to listOf(iran("روز ملی سینما")),
        (6 to 27) to listOf(iran("روز شعر و ادب فارسی", "بزرگداشت استاد شهریار")),
        (7 to 1) to listOf(iran("آغاز پاییز و سال تحصیلی")),
        (7 to 7) to listOf(iran("روز آتش‌نشانی و ایمنی", "بزرگداشت شمس تبریزی")),
        (7 to 8) to listOf(iran("روز بزرگداشت مولوی")),
        (7 to 13) to listOf(iran("روز نیروی انتظامی")),
        (7 to 14) to listOf(iran("روز دامپزشکی")),
        (7 to 16) to listOf(iran("جشن مهرگان", "جشن پاییزی ایران باستان")),
        (7 to 20) to listOf(iran("روز بزرگداشت حافظ")),
        (7 to 26) to listOf(iran("روز تربیت بدنی و ورزش")),
        (8 to 1) to listOf(iran("روز آمار و برنامه‌ریزی", "بزرگداشت بیهقی")),
        (8 to 7) to listOf(iran("روز بزرگداشت کوروش بزرگ")),
        (8 to 8) to listOf(iran("روز نوجوان", "روز پدافند غیرعامل")),
        (8 to 10) to listOf(iran("جشن آبانگان", "ایران باستان")),
        (8 to 13) to listOf(iran("روز دانش‌آموز")),
        (8 to 14) to listOf(iran("روز فرهنگ عمومی")),
        (8 to 18) to listOf(iran("روز ملی کیفیت")),
        (8 to 24) to listOf(iran("روز کتاب، کتاب‌خوانی و کتابدار")),
        (8 to 25) to listOf(iran("روز اصفهان")),
        (8 to 30) to listOf(iran("روز حکمت و فلسفه", "بزرگداشت ابونصر فارابی")),
        (9 to 9) to listOf(iran("جشن آذرگان", "ایران باستان")),
        (9 to 13) to listOf(iran("روز بیمه")),
        (9 to 15) to listOf(iran("روز حسابدار")),
        (9 to 16) to listOf(iran("روز دانشجو")),
        (9 to 25) to listOf(iran("روز پژوهش")),
        (9 to 26) to listOf(iran("روز حمل‌ونقل و رانندگان")),
        (9 to 30) to listOf(iran("شب یلدا (چله)", "بلندترین شب سال در فرهنگ ایران")),
        (10 to 3) to listOf(iran("جشن دیگان", "ایران باستان")),
        (10 to 5) to listOf(iran("روز ملی ایمنی در برابر زلزله")),
        (11 to 2) to listOf(iran("جشن بهمنگان", "ایران باستان")),
        (11 to 10) to listOf(iran("جشن سده", "جشن آتش و روشنایی ایران باستان")),
        (11 to 19) to listOf(iran("روز نیروی هوایی")),
        (11 to 22) to listOf(iran("پیروزی انقلاب اسلامی", holiday = true)),
        (11 to 29) to listOf(iran("جشن سپندارمذگان", "روز عشق و بزرگداشت زمین در ایران باستان")),
        (12 to 5) to listOf(iran("روز مهندس", "بزرگداشت خواجه نصیرالدین طوسی")),
        (12 to 15) to listOf(iran("روز درختکاری", "آغاز هفته منابع طبیعی")),
        (12 to 29) to listOf(iran("ملی شدن صنعت نفت", holiday = true)),
    )

    private val HIJRI_RELIGIOUS_EVENTS: Map<Pair<Int, Int>, List<CalendarOccasion>> = mapOf(
        (1 to 1) to listOf(rel("آغاز سال نو هجری قمری")),
        (1 to 9) to listOf(rel("تاسوعای حسینی", holiday = true)),
        (1 to 10) to listOf(rel("عاشورای حسینی", holiday = true)),
        (2 to 20) to listOf(rel("اربعین حسینی", holiday = true)),
        (2 to 28) to listOf(rel("رحلت پیامبر اکرم و شهادت امام حسن", holiday = true)),
        (3 to 17) to listOf(rel("ولادت پیامبر اکرم و امام صادق", holiday = true)),
        (6 to 3) to listOf(rel("شهادت حضرت فاطمه زهرا", holiday = true)),
        (7 to 13) to listOf(rel("ولادت امام علی (روز پدر)", holiday = true)),
        (7 to 27) to listOf(rel("مبعث پیامبر اکرم", holiday = true)),
        (8 to 15) to listOf(rel("نیمه شعبان", holiday = true)),
        (9 to 1) to listOf(rel("آغاز ماه رمضان")),
        (9 to 19) to listOf(rel("شب قدر و ضربت خوردن امام علی")),
        (9 to 21) to listOf(rel("شهادت امام علی", holiday = true)),
        (9 to 23) to listOf(rel("شب قدر")),
        (10 to 1) to listOf(rel("عید سعید فطر", holiday = true)),
        (10 to 25) to listOf(rel("شهادت امام جعفر صادق", holiday = true)),
        (12 to 10) to listOf(rel("عید سعید قربان", holiday = true)),
        (12 to 18) to listOf(rel("عید سعید غدیر خم", holiday = true)),
    )

    private val WORLD_GREGORIAN_EVENTS: Map<Pair<Int, Int>, List<CalendarOccasion>> = mapOf(
        // January
        (1 to 1) to listOf(world("آغاز سال نو میلادی", "New Year's Day")),
        (1 to 4) to listOf(world("روز جهانی خط بریل", "World Braille Day"), world("روز جهانی اسپاگتی", "مناسبت بامزه")),
        (1 to 11) to listOf(world("روز مرتب کردن میز کار", "Clean Your Desk Day")),
        (1 to 21) to listOf(world("روز جهانی در آغوش گرفتن", "Hugging Day")),
        (1 to 24) to listOf(world("روز جهانی آموزش", "International Day of Education"), world("روز خندیدن از ته دل", "Belly Laugh Day")),
        (1 to 26) to listOf(world("روز جهانی انرژی پاک", "International Day of Clean Energy")),
        (1 to 29) to listOf(world("روز گفتگو در آسانسور", "مناسبت بامزه")),
        // February
        (2 to 2) to listOf(world("روز جهانی تالاب‌ها", "World Wetlands Day")),
        (2 to 4) to listOf(world("روز جهانی مبارزه با سرطان", "World Cancer Day")),
        (2 to 5) to listOf(world("روز جهانی نوتلا", "World Nutella Day")),
        (2 to 10) to listOf(world("روز جهانی حبوبات", "World Pulses Day")),
        (2 to 11) to listOf(world("روز جهانی زنان و دختران در علم")),
        (2 to 13) to listOf(world("روز جهانی رادیو", "World Radio Day")),
        (2 to 14) to listOf(world("روز جهانی عشق (ولنتاین)", "Valentine's Day")),
        (2 to 17) to listOf(world("روز مهربانی تصادفی", "Random Acts of Kindness Day")),
        (2 to 20) to listOf(world("روز جهانی عدالت اجتماعی", "World Day of Social Justice")),
        (2 to 27) to listOf(world("روز جهانی خرس قطبی", "Polar Bear Day")),
        // March
        (3 to 3) to listOf(world("روز جهانی حیات وحش", "World Wildlife Day")),
        (3 to 5) to listOf(world("روز سم‌زدایی دیجیتال", "Digital Detox Day")),
        (3 to 8) to listOf(world("روز جهانی زن", "International Women's Day")),
        (3 to 14) to listOf(world("روز جهانی عدد پی (π) و ریاضیات", "Pi Day"), world("روز جهانی چرت زدن", "National Napping Day")),
        (3 to 20) to listOf(world("روز جهانی شادی", "International Day of Happiness")),
        (3 to 21) to listOf(world("روز جهانی شعر", "World Poetry Day"), world("روز جهانی جنگل‌ها", "International Day of Forests")),
        (3 to 22) to listOf(world("روز جهانی آب", "World Water Day")),
        (3 to 23) to listOf(world("روز جهانی هواشناسی", "World Meteorological Day")),
        (3 to 27) to listOf(world("روز جهانی تئاتر", "World Theatre Day")),
        // April
        (4 to 1) to listOf(world("دروغ آوریل", "April Fools' Day")),
        (4 to 4) to listOf(world("روز جهانی هویج", "International Carrot Day")),
        (4 to 6) to listOf(world("روز جهانی ورزش برای صلح")),
        (4 to 7) to listOf(world("روز جهانی بهداشت", "World Health Day")),
        (4 to 12) to listOf(world("روز جهانی پرواز انسان به فضا", "سفر یوری گاگارین")),
        (4 to 15) to listOf(world("روز جهانی هنر", "World Art Day")),
        (4 to 22) to listOf(world("روز جهانی زمین", "Earth Day")),
        (4 to 23) to listOf(world("روز جهانی کتاب و حق نشر", "World Book Day")),
        (4 to 27) to listOf(world("روز جهانی طراحی و گرافیک", "World Design Day")),
        (4 to 30) to listOf(world("روز جهانی جاز", "International Jazz Day")),
        // May
        (5 to 1) to listOf(world("روز جهانی کارگر", "International Workers' Day")),
        (5 to 4) to listOf(world("روز جنگ ستارگان", "May the 4th Be With You")),
        (5 to 6) to listOf(world("روز جهانی بدون رژیم غذایی", "No Diet Day")),
        (5 to 8) to listOf(world("روز جهانی صلیب سرخ و هلال احمر")),
        (5 to 12) to listOf(world("روز جهانی زنان در ریاضیات", "به افتخار مریم میرزاخانی")),
        (5 to 15) to listOf(world("روز جهانی خانواده", "International Day of Families")),
        (5 to 17) to listOf(world("روز جهانی مخابرات و جامعه اطلاعاتی")),
        (5 to 20) to listOf(world("روز جهانی زنبور عسل", "World Bee Day")),
        (5 to 21) to listOf(world("روز جهانی چای", "International Tea Day")),
        (5 to 25) to listOf(world("روز حوله و فرهنگ گیک", "Towel Day")),
        // June
        (6 to 3) to listOf(world("روز جهانی دوچرخه", "World Bicycle Day")),
        (6 to 5) to listOf(world("روز جهانی محیط زیست", "World Environment Day")),
        (6 to 8) to listOf(world("روز جهانی اقیانوس‌ها", "World Oceans Day")),
        (6 to 10) to listOf(world("روز جهانی صنایع دستی", "World Crafts Day")),
        (6 to 21) to listOf(world("روز جهانی موسیقی و یوگا", "انقلاب تابستانی")),
        // July
        (7 to 7) to listOf(world("روز جهانی شکلات", "World Chocolate Day")),
        (7 to 17) to listOf(world("روز جهانی ایموجی", "World Emoji Day")),
        (7 to 18) to listOf(world("روز جهانی نلسون ماندلا")),
        (7 to 20) to listOf(world("روز جهانی ماه", "سالگرد فرود آپولو ۱۱ روی ماه")),
        (7 to 30) to listOf(world("روز جهانی دوستی", "International Day of Friendship")),
        // August
        (8 to 8) to listOf(world("روز جهانی گربه", "International Cat Day")),
        (8 to 12) to listOf(world("روز جهانی جوانان", "International Youth Day")),
        (8 to 13) to listOf(world("روز جهانی چپ‌دست‌ها", "Left-Handers Day")),
        (8 to 19) to listOf(world("روز جهانی عکاسی", "World Photography Day")),
        // September
        (9 to 5) to listOf(world("روز جهانی خیریه", "International Day of Charity")),
        (9 to 19) to listOf(world("روز حرف زدن مثل دزدان دریایی", "مناسبت بامزه")),
        (9 to 21) to listOf(world("روز جهانی صلح", "International Day of Peace")),
        (9 to 27) to listOf(world("روز جهانی گردشگری", "World Tourism Day")),
        (9 to 30) to listOf(world("روز جهانی ترجمه", "International Translation Day")),
        // October
        (10 to 1) to listOf(world("روز جهانی قهوه", "International Coffee Day")),
        (10 to 4) to listOf(world("آغاز هفته جهانی فضا", "روز جهانی حیوانات")),
        (10 to 5) to listOf(world("روز جهانی معلم", "World Teachers' Day")),
        (10 to 10) to listOf(world("روز جهانی سلامت روان", "World Mental Health Day")),
        (10 to 16) to listOf(world("روز جهانی غذا", "World Food Day")),
        (10 to 24) to listOf(world("روز سازمان ملل متحد", "United Nations Day")),
        (10 to 31) to listOf(world("روز جهانی شهرها", "و هالووین")),
        // November
        (11 to 3) to listOf(world("روز جهانی عروس دریایی", "World Jellyfish Day")),
        (11 to 10) to listOf(world("روز جهانی علم در خدمت صلح و توسعه")),
        (11 to 13) to listOf(world("روز جهانی مهربانی", "World Kindness Day")),
        (11 to 19) to listOf(world("روز جهانی مردان", "و روز جهانی توالت (بهداشت)")),
        (11 to 21) to listOf(world("روز جهانی سلام", "World Hello Day")),
        (11 to 25) to listOf(world("روز جهانی منع خشونت علیه زنان")),
        // December
        (12 to 3) to listOf(world("روز جهانی افراد دارای معلولیت")),
        (12 to 5) to listOf(world("روز جهانی خاک", "و روز جهانی داوطلبان")),
        (12 to 10) to listOf(world("روز جهانی حقوق بشر", "و اعطای جوایز نوبل")),
        (12 to 11) to listOf(world("روز جهانی کوهستان", "International Mountain Day")),
        (12 to 21) to listOf(world("انقلاب زمستانی", "کوتاه‌ترین روز نیم‌کره شمالی")),
        (12 to 25) to listOf(world("کریسمس", "Christmas Day")),
    )

    private val ON_THIS_DAY_JALALI: Map<Pair<Int, Int>, List<CalendarOccasion>> = mapOf(
        (2 to 13) to listOf(bio("زادروز مریم میرزاخانی (۱۳۵۶)", "ریاضی‌دان و برنده مدال فیلدز")),
        (4 to 23) to listOf(bio("درگذشت مریم میرزاخانی (۱۳۹۶)", "نابغه ریاضیات جهان")),
        (7 to 15) to listOf(bio("زادروز سهراب سپهری (۱۳۰۷)", "شاعر و نقاش معاصر")),
        (11 to 24) to listOf(bio("درگذشت فروغ فرخزاد (۱۳۴۵)", "شاعر معاصر ایران")),
        (10 to 8) to listOf(bio("زادروز فروغ فرخزاد (۱۳۱۳)", "شاعر معاصر")),
    )

    private val ON_THIS_DAY_GREGORIAN: Map<Pair<Int, Int>, List<CalendarOccasion>> = mapOf(
        (1 to 4) to listOf(bio("زادروز آیزاک نیوتن (1643)", "فیزیک‌دان و ریاضی‌دان انگلیسی")),
        (1 to 7) to listOf(bio("درگذشت نیکولا تسلا (1943)", "مخترع و مهندس برق")),
        (1 to 8) to listOf(bio("زادروز استیون هاوکینگ (1942)", "فیزیک‌دان نظری و کیهان‌شناس")),
        (1 to 27) to listOf(bio("زادروز ولفگانگ آمادئوس موتزارت (1756)", "آهنگساز اتریشی")),
        (2 to 11) to listOf(bio("زادروز توماس ادیسون (1847)", "مخترع آمریکایی")),
        (2 to 12) to listOf(bio("زادروز چارلز داروین (1809)", "زیست‌شناس و بنیان‌گذار نظریه تکامل")),
        (2 to 15) to listOf(bio("زادروز گالیلئو گالیله (1564)", "اخترشناس و فیزیک‌دان ایتالیایی")),
        (2 to 24) to listOf(bio("زادروز استیو جابز (1955)", "هم‌بنیان‌گذار اپل")),
        (3 to 14) to listOf(
            bio("زادروز آلبرت اینشتین (1879)", "فیزیک‌دان نظری و برنده نوبل"),
            bio("درگذشت استیون هاوکینگ (2018)", "کیهان‌شناس بریتانیایی"),
        ),
        (3 to 20) to listOf(bio("درگذشت آیزاک نیوتن (1727)", "نویسنده کتاب اصول ریاضی فلسفه طبیعی")),
        (4 to 15) to listOf(bio("زادروز لئوناردو داوینچی (1452)", "هنرمند و دانشمند رنسانس")),
        (4 to 18) to listOf(bio("درگذشت آلبرت اینشتین (1955)", "بنیان‌گذار نظریه نسبیت")),
        (4 to 23) to listOf(bio("زادروز و درگذشت ویلیام شکسپیر", "نمایشنامه‌نویس انگلیسی (1564–1616)")),
        (5 to 2) to listOf(bio("درگذشت لئوناردو داوینچی (1519)", "نقاش و مخترع ایتالیایی")),
        (6 to 7) to listOf(bio("درگذشت آلن تورینگ (1954)", "پدر علوم کامپیوتر و هوش مصنوعی")),
        (6 to 23) to listOf(bio("زادروز آلن تورینگ (1912)", "ریاضی‌دان و رمزگشای انگلیسی")),
        (7 to 4) to listOf(bio("درگذشت ماری کوری (1934)", "فیزیک‌دان و برنده دو جایزه نوبل")),
        (7 to 10) to listOf(bio("زادروز نیکولا تسلا (1856)", "پیشگام جریان متناوب")),
        (10 to 5) to listOf(bio("درگذشت استیو جابز (2011)", "مبتکر فناوری‌های مدرن")),
        (11 to 7) to listOf(bio("زادروز ماری کوری (1867)", "کاشف رادیوم و پلونیوم")),
        (12 to 10) to listOf(bio("درگذشت آلفرد نوبل (1896)", "بنیان‌گذار جوایز نوبل")),
        (12 to 16) to listOf(bio("زادروز لودویگ فان بتهوون (1770)", "آهنگساز کلاسیک آلمانی")),
    )
}
