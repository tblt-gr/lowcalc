package io.github.tbltgr.lowcalc.core.data.backup

/** A valid file, one member per line, that each test breaks in one place. */
internal val SAMPLE =
    """
    {"format":"lowcalc-backup","version":1,"appVersion":"0.2.0","createdAt":"2027-01-05T09:00:00Z",
    "profile":{"weightKg":80.0,"bodyFat":0.2,"targetBodyFat":0.15,"activity":1.4,"themeMode":"SYSTEM"},
    "foods":[
    {"id":1,"name":"Flocons","base":"G100","barcode":"2000000000008",
    "nutrients":{"energy":370.0,"protein":13.0,"carbs":60.0,"fat":7.0,"sugar":1.0,"freeSugar":0.5},
    "origin":"MANUAL","createdAt":"2027-01-01T08:00:00Z","updatedAt":"2027-01-01T08:00:00Z","archivedAt":null},
    {"id":2,"name":"Graines","base":"PIECE","barcode":"20000004","nutrients":{"salt":0.5},
    "origin":"IMPORT","createdAt":"2027-01-01T08:00:00Z","updatedAt":"2027-01-01T08:00:00Z","archivedAt":null}
    ],
    "meals":[
    {"id":1,"name":"Porridge","createdAt":"2027-01-02T08:00:00Z","updatedAt":"2027-01-02T08:00:00Z",
    "archivedAt":null,"items":[{"foodId":1,"quantity":80.0}]},
    {"id":2,"name":"Bol","createdAt":"2027-01-02T08:00:00Z","updatedAt":"2027-01-02T08:00:00Z",
    "archivedAt":null,"items":[{"foodId":1,"quantity":40.0}]}
    ]}
    """.trimIndent()

/** [SAMPLE] with its first [old] replaced, which it must hold. */
internal fun broken(
    old: String,
    new: String,
): String {
    require(old in SAMPLE) { old }
    return SAMPLE.replaceFirst(old, new)
}
