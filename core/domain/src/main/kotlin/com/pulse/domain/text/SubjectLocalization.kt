package com.pulse.domain.text

private val SUBJECT_FA: Map<String, String> = mapOf(
    "Physics" to "فیزیک پزشکی",
    "Neurology" to "نورولوژی",
    "Ophthalmology" to "چشم‌پزشکی",
    "Pharmacology" to "فارماکولوژی",
    "Urology" to "ارولوژی",
    "Orthopedics" to "ارتوپدی",
    "Spaced Retrieval" to "مرور فاصله‌دار",
    "Pathology" to "پاتولوژی",
    "ENT" to "گوش و حلق و بینی",
    "Dermatology" to "پوست",
    "Psychiatry" to "روان‌پزشکی",
    "Genetics" to "ژنتیک",
    "Nutrition" to "تغذیه",
    "Ethics" to "اخلاق پزشکی",
    "Biostatistics" to "آمار زیستی",
    "Infectious Diseases" to "عفونی",
    "Radiology" to "رادیولوژی",
    "Surgery" to "جراحی",
    "Pediatrics" to "اطفال",
    "OB/GYN" to "زنان و زایمان",
    "All" to "همه",
    "Internal Medicine" to "داخلی",
    "Internal Medicine (total / mixed QB)" to "داخلی (کل / بانک سؤال ترکیبی)",
    "IM - Hematology" to "داخلی - هماتولوژی",
    "IM - GI" to "داخلی - گوارش",
    "IM - Cardiology" to "داخلی - قلب",
    "IM - Endocrinology" to "داخلی - غدد",
    "IM - Pulmonology" to "داخلی - ریه",
    "IM - Rheumatology" to "داخلی - روماتولوژی",
    "IM - Nephrology" to "داخلی - نفرولوژی",
)

/** Maps English subject keys from the study plan or sync payload to Persian display labels. */
fun String.toPersianSubject(): String = SUBJECT_FA[this] ?: this
