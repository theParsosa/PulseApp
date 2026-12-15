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
        (1 to 12) to listOf(iran("روز جمهوری اسلامی", holiday = true)),
        (1 to 13) to listOf(iran("جشن سیزده‌بدر (روز طبیعت)", "ایران باستان", holiday = true)),
        (1 to 19) to listOf(iran("جشن فروردینگان", "ایران باستان")),
        (2 to 1) to listOf(iran("روز بزرگداشت سعدی", "ادبیات پارسی")),
        (2 to 3) to listOf(iran("جشن اردیبهشتگان", "ایران باستان")),
        (2 to 10) to listOf(iran("روز ملی خلیج فارس")),
        (2 to 12) to listOf(iran("روز معلم")),
        (2 to 25) to listOf(iran("روز بزرگداشت فردوسی", "پاسداشت زبان فارسی")),
        (2 to 28) to listOf(iran("روز بزرگداشت حکیم عمر خیام")),
        (3 to 6) to listOf(iran("جشن خردادگان", "ایران باستان")),
        (3 to 14) to listOf(iran("رحلت امام خمینی", holiday = true)),
        (3 to 15) to listOf(iran("قیام ۱۵ خرداد", holiday = true)),
        (4 to 13) to listOf(iran("جشن تیرگان", "جشن آب و بزرگداشت آرش کمانگیر")),
        (5 to 7) to listOf(iran("جشن امردادگان", "ایران باستان")),
        (6 to 1) to listOf(iran("روز پزشک", "بزرگداشت ابوعلی‌سینا")),
        (6 to 4) to listOf(iran("جشن شهریورگان", "ایران باستان")),
        (6 to 5) to listOf(iran("روز داروسازی", "بزرگداشت محمد زکریای رازی")),
        (7 to 16) to listOf(iran("جشن مهرگان", "جشن پاییزی ایران باستان")),
        (7 to 20) to listOf(iran("روز بزرگداشت حافظ")),
        (8 to 7) to listOf(iran("روز بزرگداشت کوروش بزرگ")),
        (8 to 10) to listOf(iran("جشن آبانگان", "ایران باستان")),
        (9 to 9) to listOf(iran("جشن آذرگان", "ایران باستان")),
        (9 to 16) to listOf(iran("روز دانشجو")),
        (9 to 30) to listOf(iran("شب یلدا (چله)", "بلندترین شب سال در فرهنگ ایران")),
        (10 to 5) to listOf(iran("روز ملی ایمنی در برابر زلزله")),
        (11 to 10) to listOf(iran("جشن سده", "جشن آتش و روشنایی ایران باستان")),
        (11 to 22) to listOf(iran("پیروزی انقلاب اسلامی", holiday = true)),
        (11 to 29) to listOf(iran("جشن سپندارمذگان", "روز عشق و بزرگداشت زمین در ایران باستان")),
        (12 to 5) to listOf(iran("روز مهندس", "بزرگداشت خواجه نصیرالدین طوسی")),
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
        (1 to 1) to listOf(world("آغاز سال نو میلادی", "New Year's Day")),
        (1 to 24) to listOf(world("روز جهانی آموزش", "International Day of Education")),
        (2 to 4) to listOf(world("روز جهانی مبارزه با سرطان", "World Cancer Day")),
        (2 to 11) to listOf(world("روز جهانی زنان و دختران در علم")),
        (3 to 8) to listOf(world("روز جهانی زن", "International Women's Day")),
        (3 to 14) to listOf(world("روز جهانی عدد پی (π) و ریاضیات", "Pi Day")),
        (3 to 20) to listOf(world("روز جهانی شادی", "International Day of Happiness")),
        (3 to 21) to listOf(world("روز جهانی شعر", "World Poetry Day")),
        (4 to 7) to listOf(world("روز جهانی بهداشت", "World Health Day")),
        (4 to 22) to listOf(world("روز جهانی زمین", "Earth Day")),
        (4 to 23) to listOf(world("روز جهانی کتاب و حق نشر", "World Book Day")),
        (5 to 17) to listOf(world("روز جهانی مخابرات و جامعه اطلاعاتی")),
        (6 to 5) to listOf(world("روز جهانی محیط زیست", "World Environment Day")),
        (6 to 21) to listOf(world("روز جهانی موسیقی و انقلاب تابستانی")),
        (7 to 20) to listOf(world("روز جهانی ماه", "سالگرد فرود آپولو ۱۱ روی ماه")),
        (8 to 19) to listOf(world("روز جهانی عکاسی", "World Photography Day")),
        (9 to 21) to listOf(world("روز جهانی صلح", "International Day of Peace")),
        (10 to 1) to listOf(world("روز جهانی قهوه", "International Coffee Day")),
        (10 to 4) to listOf(world("آغاز هفته جهانی فضا", "پرتاب اسپوتنیک ۱")),
        (10 to 10) to listOf(world("روز جهانی سلامت روان", "World Mental Health Day")),
        (11 to 10) to listOf(world("روز جهانی علم در خدمت صلح و توسعه")),
        (11 to 19) to listOf(world("روز جهانی مردان")),
        (12 to 10) to listOf(world("روز جهانی حقوق بشر", "و اعطای جوایز نوبل")),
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
