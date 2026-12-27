# ملفاتي 1.3

- إصلاح السبب الحقيقي لصفوف الإعدادات الميتة: كل دايلوج كان مبنيًا من context بلا window token، فكان يرمي استثناء عند العرض ويُبتلع بصمت. الآن يُبنى من الـActivity نفسها.
- شريط أحمر على الشاشة الرئيسية يعرض آخر استثناء محفوظ بلا أي ضغط، والضغط عليه يفتح الاستاك الكامل.
- الحارس يسجّل اسم الصف والوقت واسم الاستثناء ورسالته قبل أن يبتلع أي خطأ.
- شريط تحذيري إذا فُتحت الإعدادات ثلاث مرات ولم تصل أي لمسة إلى صف.
- اختبار يمنع تكرار الخطأ: أي دايلوج في المشروع يُفحص، ويُسمّى الملف والسطر إذا بُني من context بلا Activity.

## English
- Fixed the real cause of the dead settings rows: every dialog was built from a context with no window token, so it threw on show and was swallowed. It is now built from the Activity itself.
- A red strip on the home screen shows the last saved exception with nothing pressed; tapping it opens the full stack.
- The guard records the row label, time, exception class and message before swallowing anything.
- An amber strip appears if Settings was opened three times and no tap ever reached a row.
- A test that stops this coming back: every dialog in the project is checked, and the file and line are named if it is built from a context without an Activity.
