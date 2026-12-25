package id.my.lppai.corner.prayer

import java.util.Calendar

/** Petugas khotib & imam shalat Jum'at Masjid KH. Shoefyan AW., UNISDA Lamongan. */
data class JumatDuty(
    val year: Int,
    val month: Int, // 1..12
    val day: Int,
    val pasaran: String, // Legi, Pahing, Pon, Wage, Kliwon
    val khotib: String,
) {
    val dayKey: Int get() = year * 10000 + month * 100 + day
    val dateLabel: String get() = "$day ${JumatSchedule.MONTHS[month - 1]} $year"
    val monthLabel: String get() = "${JumatSchedule.MONTH_NAMES[month - 1]} $year"
}

object JumatSchedule {
    val MONTHS = listOf("Jan", "Feb", "Mar", "Apr", "Mei", "Jun", "Jul", "Agu", "Sep", "Okt", "Nov", "Des")
    val MONTH_NAMES = listOf(
        "Januari", "Februari", "Maret", "April", "Mei", "Juni",
        "Juli", "Agustus", "September", "Oktober", "November", "Desember"
    )

    /**
     * Cadangan sampai jadwal dari portal pertama kali terbaca (lihat [JumatScheduleStore]):
     * daftar petugas tahun 2026 (Juli–Desember). Tanggal disesuaikan dengan hari Jum'at
     * sebenarnya: di dokumen aslinya Jum'at Kliwon Juli tertulis 07/07 (seharusnya 17/07)
     * dan Oktober tertulis bulan 09 (seharusnya 10).
     */
    val FALLBACK = listOf(
        JumatDuty(2026, 7, 3, "Legi", "Prof. Dr. KH. M. Afif Hasbullah, S.H., M.Hum"),
        JumatDuty(2026, 7, 10, "Pon", "Dr. Zainul Hakim, M.H.I"),
        JumatDuty(2026, 7, 17, "Kliwon", "Dr. Sauqi Futaqi, M.Pd"),
        JumatDuty(2026, 7, 24, "Pahing", "M. Naqouib Ashrofun Nashr, M.Pd"),
        JumatDuty(2026, 7, 31, "Wage", "Syuhada', M.E.I"),

        JumatDuty(2026, 8, 7, "Legi", "Dr. Khoirul Huda, S.Pd., M.Hum"),
        JumatDuty(2026, 8, 14, "Pon", "Mahbub Junaidi, M.Th.I., M.Pd"),
        JumatDuty(2026, 8, 21, "Kliwon", "Iib Marzuqi, M.Pd"),
        JumatDuty(2026, 8, 28, "Pahing", "Dr. KH. Muhid, M.Ag"),

        JumatDuty(2026, 9, 4, "Wage", "KH. Ali Saerozi Yusuf"),
        JumatDuty(2026, 9, 11, "Legi", "Mukhamad Ali Musyaffa', Lc., M.Pd"),
        JumatDuty(2026, 9, 18, "Pon", "Dr. Abdul Halim, M.Pd"),
        JumatDuty(2026, 9, 25, "Kliwon", "Dr. Sauqi Futaqi, M.Pd"),

        JumatDuty(2026, 10, 2, "Pahing", "Prof. Dr. KH. M. Afif Hasbullah, S.H., M.Hum"),
        JumatDuty(2026, 10, 9, "Wage", "Ata Amrullah, S.St., M.Tr. Kom"),
        JumatDuty(2026, 10, 16, "Legi", "Syuhada', M.E.I"),
        JumatDuty(2026, 10, 23, "Pon", "KH. Salim Azhar"),
        JumatDuty(2026, 10, 30, "Kliwon", "Mahbub Junaidi, M.Th.I., M.Pd"),

        JumatDuty(2026, 11, 6, "Pahing", "H. Agus Anas, Lc., M.Pd"),
        JumatDuty(2026, 11, 13, "Wage", "Dr. KH. Khotib Sholeh, M.Ag"),
        JumatDuty(2026, 11, 20, "Legi", "KH. Said Humaidi, M.Pd"),
        JumatDuty(2026, 11, 27, "Pon", "Mukhamad Ali Musyaffa', Lc., M.Pd"),

        JumatDuty(2026, 12, 4, "Kliwon", "M. Hafidh Nashrullah, S.E., MM"),
        JumatDuty(2026, 12, 11, "Pahing", "Ata Amrullah, S.St., M.Tr. Kom"),
        JumatDuty(2026, 12, 18, "Wage", "KH. Abdul Jalil Umar, S.H., M.Pd"),
        JumatDuty(2026, 12, 25, "Legi", "Dr. Abdul Halim, M.Pd"),
    )

    fun todayKey(now: Calendar = Calendar.getInstance()): Int =
        now.get(Calendar.YEAR) * 10000 + (now.get(Calendar.MONTH) + 1) * 100 + now.get(Calendar.DAY_OF_MONTH)

    /** Jum'at hari ini atau yang akan datang; null bila daftar sudah habis. */
    fun next(duties: List<JumatDuty>, now: Calendar = Calendar.getInstance()): JumatDuty? {
        val today = todayKey(now)
        return duties.firstOrNull { it.dayKey >= today }
    }

    /** Satu baris dari portal; null bila tanggalnya rusak atau namanya kosong. */
    fun parse(date: String, pasaran: String, khotib: String): JumatDuty? {
        val match = Regex("""(\d{4})-(\d{2})-(\d{2})""").matchEntire(date.trim()) ?: return null
        val (year, month, day) = match.destructured.toList().map { it.toInt() }
        if (month !in 1..12 || day !in 1..31 || khotib.isBlank()) return null
        return JumatDuty(year, month, day, pasaran.trim(), khotib.trim())
    }

    /** Rentang tahun, mis. "2026" atau "2026 – 2027"; null bila daftar kosong. */
    fun yearsLabel(duties: List<JumatDuty>): String? {
        val first = duties.minOfOrNull { it.year } ?: return null
        val last = duties.maxOf { it.year }
        return if (first == last) "$first" else "$first – $last"
    }

    /** Rentang bulan, mis. "Juli – Desember 2026" atau "Juli 2026 – Maret 2027"; null bila daftar kosong. */
    fun rangeLabel(duties: List<JumatDuty>): String? {
        val first = duties.minByOrNull { it.dayKey } ?: return null
        val last = duties.maxBy { it.dayKey }
        return when {
            first.monthLabel == last.monthLabel -> last.monthLabel
            first.year == last.year -> "${MONTH_NAMES[first.month - 1]} – ${last.monthLabel}"
            else -> "${first.monthLabel} – ${last.monthLabel}"
        }
    }

    /** Selisih hari dari hari ini ke tanggal petugas. */
    fun daysUntil(duty: JumatDuty, now: Calendar = Calendar.getInstance()): Int {
        val start = (now.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }
        val target = (start.clone() as Calendar).apply { set(duty.year, duty.month - 1, duty.day) }
        return ((target.timeInMillis - start.timeInMillis + 3_600_000) / 86_400_000L).toInt()
    }
}
