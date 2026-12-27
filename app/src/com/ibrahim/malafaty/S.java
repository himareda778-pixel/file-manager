package com.ibrahim.malafaty;

import java.util.HashMap;
import java.util.Map;

/** All user-visible text, Arabic and English, keyed. */
public class S {

    private static String lang = "ar";

    public static void setLang(String l) { lang = l; }

    public static String lang() { return lang; }

    private static final Map<String, String> ar = new HashMap<>();
    private static final Map<String, String> en = new HashMap<>();

    public static String t(String key) {
        Map<String, String> m = "en".equals(lang) ? en : ar;
        String v = m.get(key);
        if (v == null) v = ar.get(key);
        return v == null ? key : v;
    }

    public static String t(String key, Object... args) {
        try {
            return String.format(t(key), args);
        } catch (Exception e) {
            return t(key);
        }
    }

    /** Every key in the table, so tests can prove each one has both languages. */
    static java.util.Set<String> keys() { return ar.keySet(); }

    static String arText(String k) { return ar.get(k); }

    static String enText(String k) { return en.get(k); }

    private static void p(String key, String a, String e) {
        ar.put(key, a);
        en.put(key, e);
    }

    static {
        p("app_name", "ملفاتي", "Malafaty");
        p("app_subtitle", "مدير الملفات", "File manager");

        // units
        p("unit_b", "بايت", "B");
        p("unit_kb", "كيلوبايت", "KB");
        p("unit_mb", "ميجابايت", "MB");
        p("unit_gb", "جيجابايت", "GB");
        p("unit_tb", "تيرابايت", "TB");

        // home
        p("storage_title", "مساحة التخزين", "Storage");
        p("storage_used", "مستخدمة %s من أصل %s", "%s used of %s");
        p("storage_used_short", "%s مستخدمة", "%s used");
        p("storage_of_total", "من أصل %s", "of %s");
        p("tile_images", "الصور", "Photos");
        p("tile_video", "الفيديو", "Videos");
        p("tile_docs", "المستندات", "Documents");
        p("tile_audio", "الصوتيات", "Audio");
        p("tile_apps", "التطبيقات", "Apps");
        p("tile_downloads", "التنزيلات", "Downloads");
        p("trash_title", "سلة المهملات", "Trash");
        p("trash_empty", "السلة فارغة", "Trash is empty");
        p("trash_items", "%d عنصر", "%d items");
        p("parts_title", "تفاصيل المساحة", "Storage details");
        p("parts_hint", "اضغط على أي قسم لعرض ملفاته", "Tap a part to open its files");
        p("parts_system", "النظام", "System");
        p("parts_apps", "التطبيقات", "Apps");
        p("parts_images", "الصور", "Photos");
        p("parts_video", "الفيديو", "Videos");
        p("parts_docs", "المستندات", "Documents");
        p("parts_other", "أخرى", "Other");
        p("storage_unknown", "غير متاح", "Not available");
        p("search", "بحث", "Search");
        p("search_hint", "ابحث باسم الملف أو المجلد", "Search by file or folder name");
        p("search_min", "اكتب حرفين على الأقل", "Type at least two letters");
        p("search_running", "جارٍ البحث…", "Searching…");
        p("search_none", "لا توجد نتائج", "No results");
        p("search_results", "%d نتيجة", "%d results");
        p("perm_all_files", "الوصول إلى كل الملفات مطلوب لتصفح الهاتف", "All files access is needed to browse the phone");
        p("perm_media", "صلاحية الصور والفيديو والصوت مطلوبة", "Photos, video and audio permission is needed");
        p("common_allow", "السماح", "Allow");
        p("common_copy", "نسخ", "Copy");
        p("crash_title", "التطبيق أغلق آخر مرة — التفاصيل", "The app closed last time - details");
        p("crash_card_title", "التطبيق قفل آخر مرة", "The app closed last time");
        p("error_log_last", "آخر خطأ:", "Last error:");
        p("error_log_all", "كل الأخطاء المسجلة:", "All logged errors:");
        p("error_log_trail", "آخر الأحداث:", "Recent events:");
        p("crash_dialog_title", "خطأ: %s", "Error: %s");
        p("settings_error_log", "تقرير الأخطاء", "Error report");
        p("perms_first_title", "الصلاحيات", "Permissions");
        p("perms_first_body", "عشان المساحة والأقسام تظهر صح:\n• «الوصول إلى كل الملفات» لتصفح مجلدات الهاتف.\n• صلاحية الصور والفيديو والصوت لعرض الأقسام.\n• «إحصاءات الاستخدام» لحساب حجم التطبيقات.\nمن غيرها الأرقام هتظهر «غير متاح».", "For the storage numbers to be right:\n• All files access, to browse the phone folders.\n• Photos, video and audio permission for the sections.\n• Usage access, to measure the apps.\nWithout them the numbers show as not available.");
        p("perms_grant", "منح الآن", "Grant now");
        p("perm_need_all_title", "محتاج إذن الوصول لكل الملفات", "All files access is needed");
        p("perm_need_all_body", "عشان أفتح المجلد وأعرض ملفاته، لازم تسمح للتطبيق بإدارة كل الملفات.", "To open the folder and list its files, the app needs all files access.");
        p("perm_need_usage_title", "محتاج إحصاءات الاستخدام", "Usage access is needed");
        p("perm_need_usage_body", "امنح إحصاءات الاستخدام لكي يعرض التطبيق حجم كل تطبيق.", "Grant usage access so the app can measure each app.");
        p("crash_card_sub", "اضغط شوف السبب", "Tap to see the reason");
        p("crash_clear", "مسح", "Clear");
        p("common_copied", "تم النسخ", "Copied");
        p("error_log_empty", "لا توجد أخطاء مسجلة", "No errors logged");
        p("perm_title", "صلاحيات الوصول", "Access permissions");
        p("perm_body", "لكي يعمل التطبيق على ملفاتك:\n• «الوصول إلى كل الملفات» لتصفح مجلدات الهاتف.\n• صلاحية الصور والفيديو والصوت لعرض الأقسام.\n• صلاحية الإشعارات لتنبيه امتلاء التخزين.\nيمكنك منحها الآن، أو لاحقاً من الإعدادات.", "For the app to work with your files:\n• All files access to browse the phone folders.\n• Photos, video and audio permission for the sections.\n• Notifications for the storage alert.\nYou can grant them now or later from Settings.");
        p("perm_continue", "متابعة", "Continue");
        p("perm_later", "لاحقاً", "Later");
        p("perm_all_files_title", "الوصول إلى كل الملفات", "All files access");
        p("perm_all_files_body", "سيُفتح إعدادات النظام. اختر «ملفاتي» ثم فعّل «السماح بإدارة كل الملفات»، ثم ارجع للتطبيق.", "The system settings will open. Choose Malafaty, turn on \"Allow management of all files\", then come back.");

        // menu
        p("menu", "القائمة", "Menu");
        p("menu_themes", "الثيمات", "Themes");
        p("menu_themes_sub", "شكل التطبيق وألوانه", "App look and colours");
        p("menu_font", "الخط", "Font");
        p("menu_font_sub", "نوع الخط وحجمه", "Font family and size");
        p("menu_settings", "الإعدادات", "Settings");
        p("menu_settings_sub", "مكان الحفظ والترتيب والملفات المخفية", "Save location, sorting, hidden files");

        // themes
        p("themes_title", "الثيمات", "Themes");
        p("settings_perms", "الصلاحيات", "Permissions");
        p("viewer_ask_title", "بأي عارض تفتح هذا الملف؟", "Open this file with?");
        p("viewer_ask_short", "لم يُحدد بعد", "Not set yet");
        p("viewer_choose", "اختر العارض", "Choose the viewer");
        p("viewer_app", "عارض البرنامج", "In-app viewer");
        p("viewer_device", "عارض الجهاز", "Device app");
        p("viewer_image", "عارض الصور", "Image viewer");
        p("viewer_video", "مشغّل الفيديو", "Video player");
        p("viewer_audio", "مشغّل الصوت", "Audio player");
        p("viewer_error", "تعذّر عرض هذا الملف", "Can\'t show this file");
        p("themes_mode", "الوضع", "Mode");
        p("mode_auto", "اتبع النظام", "Follow system");
        p("mode_light", "فاتح", "Light");
        p("mode_dark", "غامق", "Dark");
        p("selected", "مُختار", "Selected");

        // font
        p("font_title", "الخط", "Font");
        p("font_family", "نوع الخط", "Font family");
        p("font_size", "حجم الخط", "Font size");
        p("font_preview", "معاينة النص", "Preview");
        p("font_preview_text", "ملفاتي — مدير ملفات لهاتفك", "Malafaty — a file manager for your phone");
        p("font_preview_sub", "تصفح كل مجلدات الهاتف واعرف مساحتك الحقيقية.", "Browse every folder and see your real storage.");
        p("size_small", "صغير", "Small");
        p("size_normal", "عادي", "Normal");
        p("size_large", "كبير", "Large");
        p("size_xlarge", "كبير جداً", "Extra large");
        p("family_default", "الافتراضي", "Default");
        p("family_light", "خفيف", "Light");
        p("family_condensed", "مضغوط", "Condensed");
        p("family_serif", "مستقيم", "Serif");
        p("family_mono", "ثابت العرض", "Monospace");

        // browser
        p("browser_default_title", "الملفات", "Files");
        p("browser_hint", "اضغط للفتح، واضغط مطولاً للمزيد من الخيارات", "Tap to open, press and hold for more");
        p("browser_hint_apps", "اضغط على التطبيق لفتحه، واضغط مطولاً للمعلومات", "Tap an app to open it, press and hold for details");
        p("browser_hint_pick", "تنقل بين المجلدات ثم اختر الوجهة", "Browse to a folder, then choose it");
        p("browser_count", "%d عنصر", "%d items");
        p("browser_folder", "مجلد", "Folder");
        p("browser_empty", "لا توجد عناصر هنا", "Nothing here");
        p("browser_missing", "هذا المجلد غير متاح", "This folder is not available");
        p("browser_unreadable_why", "أندرويد 11 وما بعده يحمي هذا المجلد من كل التطبيقات، وليس ملفاتي وحده.", "Android 11 and later protects this folder from every app, not just Malafaty.");
        p("browser_open_parent", "افتح المجلد الأعلى", "Open the folder above");
        p("browser_grant_all", "امنح الوصول لكل الملفات", "Allow all files access");
        p("browser_need_all", "ملفاتي يحتاج إذن «الوصول لكل الملفات» ليفتح هذا المجلد.", "Malafaty needs the All files access permission to open this folder.");
        p("browser_protected_title", "مجلد محمي", "Protected folder");
        p("browser_protected_body", "أندرويد 11 وما بعده يمنع كل التطبيقات من قراءة Android/data وAndroid/obb، حتى بعد منح الوصول لكل الملفات. ملفات التطبيقات تجدها في قسم «التطبيقات».", "Android 11 and later blocks every app from reading Android/data and Android/obb, even with All files access. App files are listed under Apps.");
        p("system_space_title", "مساحة النظام", "System space");
        p("system_space_body", "مساحة النظام هي المساحة التي يشغلها أندرويد نفسه، وليست مجلدًا يمكن تصفحه. ملفات التطبيقات تجدها في قسم «التطبيقات»، وباقي ملفاتك في «ملفات أخرى».", "System space is what Android itself occupies; it is not a folder you can browse. App files are under Apps, and the rest of your files under Other files.");
        p("system_space_open", "إعدادات التخزين", "Storage settings");
        p("browser_unreadable", "لا يمكن قراءة هذا المجلد", "This folder cannot be read");
        p("browser_media_perm", "لم تُمنح صلاحية قراءة الوسائط بعد", "Media permission has not been granted");
        p("browser_no_apps", "لا توجد تطبيقات", "No apps");
        p("browser_pick", "اختيار هذا المجلد", "Choose this folder");
        p("browser_new_folder", "مجلد جديد", "New folder");
        p("browser_sort", "الترتيب", "Sort");
        p("sort_name_asc", "الاسم (أ - ي)", "Name (A - Z)");
        p("sort_name_desc", "الاسم (ي - أ)", "Name (Z - A)");
        p("sort_date_new", "التاريخ (الأحدث أولاً)", "Date (newest first)");
        p("sort_date_old", "التاريخ (الأقدم أولاً)", "Date (oldest first)");
        p("sort_size_big", "الحجم (الأكبر أولاً)", "Size (largest first)");
        p("sort_size_small", "الحجم (الأصغر أولاً)", "Size (smallest first)");
        p("sort_type", "النوع", "Type");
        p("action_open", "فتح", "Open");
        p("action_share", "مشاركة", "Share");
        p("action_rename", "إعادة تسمية", "Rename");
        p("action_copy", "نسخ إلى مجلد آخر", "Copy to another folder");
        p("action_move", "نقل إلى مجلد آخر", "Move to another folder");
        p("action_delete", "حذف", "Delete");
        p("action_info", "معلومات", "Details");
        p("action_app_info", "معلومات التطبيق", "App info");
        p("rename_title", "إعادة تسمية", "Rename");
        p("new_folder_hint", "اسم المجلد", "Folder name");
        p("common_save", "حفظ", "Save");
        p("common_create", "إنشاء", "Create");
        p("common_cancel", "إلغاء", "Cancel");
        p("delete_title", "حذف", "Delete");
        p("delete_message", "سيُنقل «%s» إلى سلة المهملات.", "\"%s\" will be moved to the trash.");
        p("working", "جارٍ التنفيذ…", "Working…");
        p("deleted_ok", "تم النقل إلى سلة المهملات", "Moved to the trash");
        p("delete_failed", "تعذر الحذف", "Could not delete");
        p("rename_ok", "تمت إعادة التسمية", "Renamed");
        p("rename_failed", "تعذرت إعادة التسمية", "Could not rename");
        p("name_exists", "يوجد عنصر بنفس الاسم", "An item with this name already exists");
        p("folder_created", "تم إنشاء المجلد", "Folder created");
        p("folder_failed", "تعذر إنشاء المجلد", "Could not create the folder");
        p("details_title", "معلومات", "Details");
        p("details_name", "الاسم", "Name");
        p("details_path", "المسار", "Path");
        p("details_size", "الحجم", "Size");
        p("details_modified", "آخر تعديل", "Last modified");
        p("details_type", "النوع", "Type");
        p("common_done", "تم", "Done");
        p("open_with", "فتح باستخدام", "Open with");
        p("share_with", "مشاركة", "Share with");
        p("no_app_for_file", "لا يوجد تطبيق يفتح هذا النوع من الملفات", "No app can open this file type");
        p("cannot_open", "تعذر فتح الملف", "Could not open the file");
        p("cannot_share", "تعذر مشاركة الملف", "Could not share the file");
        p("cannot_edit", "لا يمكن تعديل هذا العنصر", "This item cannot be edited");
        p("cannot_delete", "لا يمكن حذف هذا العنصر من هنا", "This item cannot be deleted here");
        p("copied_ok", "تم النسخ", "Copied");
        p("moved_ok", "تم النقل", "Moved");
        p("op_failed", "تعذرت العملية", "The operation failed");
        p("copy_to", "نسخ إلى", "Copy to");
        p("move_to", "نقل إلى", "Move to");
        p("no_app_launch", "لا يمكن فتح هذا التطبيق", "This app cannot be opened");
        p("app_details_failed", "تعذر فتح معلومات التطبيق", "Could not open the app info");
        p("file_missing", "الملف غير موجود", "The file does not exist");

        // trash screen
        p("trash_hint", "العناصر المحذوفة تبقى هنا حتى تستعيدها أو تحذفها نهائياً", "Deleted items stay here until you restore or remove them");
        p("trash_empty_all", "إفراغ", "Empty");
        p("action_restore", "استعادة", "Restore");
        p("action_delete_forever", "حذف نهائي", "Delete permanently");
        p("restore_ok", "تمت الاستعادة", "Restored");
        p("restore_failed", "تعذرت الاستعادة", "Could not restore");
        p("confirm_delete_title", "حذف نهائي", "Delete permanently");
        p("confirm_delete_message", "سيُحذف «%s» نهائياً ولا يمكن استرجاعه.", "\"%s\" will be deleted for good and cannot be recovered.");
        p("confirm_empty_title", "إفراغ السلة", "Empty the trash");
        p("confirm_empty_message", "سيتم حذف كل العناصر نهائياً.", "All items will be deleted for good.");
        p("deleted_at", "حُذف %s", "Deleted %s");

        // settings
        p("settings_title", "الإعدادات", "Settings");
        p("settings_files", "الملفات", "Files");
        p("settings_save_folder", "مكان الحفظ", "Save location");
        p("settings_save_folder_none", "لم يُحدد", "Not set");
        p("settings_motion_section", "الحركة", "Motion");
        p("settings_reduce_motion", "إيقاف حركة الخلفية", "Stop background motion");
        p("settings_reduce_motion_sub", "تتوقف الفقاعات عند موضعها الحالي وتفضل ثابتة", "The bubbles freeze where they are and stay still");
        p("settings_show_hidden", "إظهار الملفات المخفية", "Show hidden files");
        p("settings_show_hidden_sub", "عرض الملفات التي تبدأ بنقطة", "Show files that start with a dot");
        p("settings_sort", "الترتيب الافتراضي", "Default sorting");
        p("settings_ascending", "ترتيب تصاعدي", "Ascending order");
        p("settings_ascending_sub", "تصاعدي بدل تنازلي", "Ascending instead of descending");
        p("settings_view_home", "شكل العرض في الرئيسية", "Home view mode");
        p("settings_view", "طريقة العرض", "View mode");
        p("view_grid", "شبكة", "Grid");
        p("view_list", "قائمة", "List");
        p("settings_language", "اللغة", "Language");
        p("language_ar", "العربية", "Arabic");
        p("language_en", "الإنجليزية", "English");
        p("settings_lock", "قفل التطبيق", "App lock");
        p("settings_lock_sub", "كلمة سر أو بصمة عند الفتح", "Password or fingerprint on opening");
        p("settings_lock_type", "نوع القفل", "Lock type");
        p("lock_password", "كلمة سر", "Password");
        p("lock_biometric", "بصمة", "Fingerprint");
        p("lock_biometric_sub", "بصمة (مع كلمة السر كبديل)", "Fingerprint (password as fallback)");
        p("settings_change_password", "تغيير كلمة السر", "Change password");
        p("settings_notify", "إشعار امتلاء التخزين", "Storage full alert");
        p("settings_notify_sub", "تنبيه عندما تقل المساحة المتاحة", "Alert when free space runs low");
        p("settings_threshold", "حد التنبيه", "Alert threshold");
        p("settings_threshold_value", "%d%% متبقٍ", "%d%% left");
        p("state_on", "مُفعّل", "On");
        p("state_off", "مُتوقف", "Off");
        p("settings_about", "عن التطبيق", "About");
        p("about_github", "GitHub", "GitHub");
        p("settings_about_sub", "ملفاتي %s", "Malafaty %s");
        p("settings_appearance", "المظهر", "Appearance");
        p("settings_protection", "الحماية", "Protection");
        p("settings_alerts", "التنبيهات", "Alerts");
        p("settings_info", "معلومات", "Information");
        p("password_short", "كلمة السر قصيرة", "The password is too short");
        p("password_mismatch", "الكلمتان غير متطابقتين", "The two passwords do not match");
        p("password_wrong", "كلمة السر غير صحيحة", "Wrong password");
        p("password_set_title", "تعيين كلمة السر", "Set a password");
        p("password_hint", "كلمة سر من 4 أرقام على الأقل", "At least 4 digits");
        p("password_confirm", "تأكيد كلمة السر", "Confirm the password");
        p("password_current", "كلمة السر الحالية", "Current password");
        p("password_enter", "كلمة السر", "Password");
        p("common_confirm", "تأكيد", "Confirm");
        p("lock_type_title", "نوع القفل", "Lock type");
        p("lock_unlock_title", "تأكيد إلغاء القفل", "Confirm turning the lock off");
        p("notify_on", "سيتم تنبيهك عند قلة المساحة", "You will be alerted when space runs low");
        p("save_folder_pick", "اختيار مجلد الحفظ", "Choose the save folder");

        // lock screen
        p("lock_title", "ملفاتي مقفل", "Malafaty is locked");
        p("lock_sub", "أدخل كلمة السر للمتابعة", "Enter your password to continue");
        p("lock_enter", "دخول", "Unlock");
        p("lock_use_biometric", "استخدام البصمة", "Use fingerprint");

        // about
        p("about_title", "عن التطبيق", "About");
        p("about_wanted_charges", "بناء تطبيقات، وترتيب ملفات، وتعديل شريط المهام.", "Building apps, sorting files, and editing the taskbar.");
        p("about_wanted_reward", "المكافأة: صاحب يقف معك", "Reward: a friend who stands with you");
        p("about_accounts", "حساباته", "His accounts");
        p("about_role", "صاحب هذا التطبيق", "The owner of this app");
        p("about_made", "صُنع لإبراهيم، وهذه الصفحة له.", "Made for Ibrahim, and this page is his.");
        p("about_version", "الإصدار %s", "Version %s");
        p("about_desc", "مدير ملفات لهاتفك: تصفح كل المجلدات، وانقل وانسخ ونظّم، واعرف مساحتك الحقيقية.",
                "A file manager for your phone: browse every folder, move, copy and organise, and see your real storage.");
        p("about_developer", "تطوير", "Developed by");
        p("cannot_open_link", "تعذر فتح الرابط", "Could not open the link");
        p("title_phone_files", "ملفات الهاتف", "Phone files");
        p("title_system_files", "ملفات النظام", "System files");
        p("title_app_files", "ملفات التطبيقات", "App files");
        p("title_other_files", "ملفات أخرى", "Other files");
        p("title_downloads", "التنزيلات", "Downloads");
        p("notif_channel", "امتلاء التخزين", "Storage space");
        p("notif_channel_desc", "تنبيه عندما تقترب مساحة الهاتف من الامتلاء", "Alert when the phone is running out of space");
        p("notif_title", "مساحة التخزين تقترب من الامتلاء", "Storage is running low");
        p("notif_text", "المتبقي %s من أصل %s (%d%%)", "%s left of %s (%d%%)");
        p("volume_phone", "ذاكرة الهاتف", "Phone storage");
        p("volume_card", "بطاقة الذاكرة", "Memory card");
        p("settings_storage_style", "شكل كارت التخزين", "Storage card style");
        p("style_bar", "شريط", "Bar");
        p("style_circle", "دائرة", "Circle");
    }
}
