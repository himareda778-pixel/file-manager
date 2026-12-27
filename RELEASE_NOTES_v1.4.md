# ملفاتي 1.4

- لا شيء على الشاشة الرئيسية يشير إلى وجود خطأ. التشخيص اختياري بالكامل.
- إصلاح صفوف الإعدادات الميتة كما في 1.3: كل دايلوج يُبنى من الـActivity نفسها، لأن أي context آخر لا يحمل window token.
- تقرير الأخطاء داخل الإعدادات يعرض آخر استثناء كاملًا (الكلاس والرسالة والاستاك)، ثم كل الأخطاء المسجلة، ثم آخر الأحداث.
- الحارس يسجّل اسم الصف والوقت واسم الاستثناء ورسالته قبل أن يبتلع أي خطأ.
- اختبار يمنع تكرار الخطأ: أي دايلوج يُفحص، ويُسمّى الملف والسطر إذا بُني من context بلا Activity. وأي استثناء في صف يفشل التشغيل الآلي.

## English
- Nothing on the home screen hints that anything failed. Diagnostics are opt-in only.
- The dead settings rows fix from 1.3 stays: every dialog is built from the Activity itself, since any other context carries no window token.
- The error report inside Settings shows the last exception in full (class, message, stack), then all logged errors, then recent events.
- The guard records the row label, time, exception class and message before it swallows anything.
- A test that stops this returning: every dialog is checked, and the file and line are named if it is built from a context without an Activity. Any exception in a row fails the automated run.
