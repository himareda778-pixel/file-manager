# ملفاتي 1.9

- **«عن التطبيق» بقت صفحة نظيفة تصلح لأي حد يفتح التطبيق.** اتشالت منها الصور (صورة الغروب والبورتريه)، وبوستر «مطلوب» وكل اللي تحته، وقسم «الذي بنيناه». فضل: الاسم، وسطر «صاحب هذا التطبيق»، وكارت التطبيق وإصداره ووصفه، وحساباته، وسطر «صُنع لإبراهيم، وهذه الصفحة له».
- **أيقونات الحسابات بقت الشعارات الحقيقية**: شعار Instagram، وشعار TikTok، وشعار Facebook، وشعار GitHub — مرسومة مسارات في الكود، فمفيش أي تحميل وقت التشغيل، ومفيش ملفات صور في الحزمة.
- **إصلاح تصفح «ملفات النظام».** كان الضغط على «النظام» في تفاصيل المساحة يفتح مجلد `Android/`، واللي أندرويد 11+ ما بيديش أي تطبيق قراءته من غير إذن «الوصول لكل الملفات»، فكانت الشاشة تطلع كارت «لا يمكن قراءة هذا المجلد» وخلاص.
  - دلوقتي «النظام» ما بيفتحش مجلدًا أصلًا: بيشرح إن مساحة النظام هي مساحة أندرويد نفسه، وبيديك زر «إعدادات التخزين».
  - وأي مجلد محتاج إذن «الوصول لكل الملفات» بقى الكارت بيقول كده وبيعطيك زر **«امنح الوصول لكل الملفات»** يفتح شاشة الإذن للتطبيق، وأول ما ترجع بيفتح المجلد.
  - والمجلدات اللي أندرويد بيمنعها من كل التطبيقات (`Android/data` و`Android/obb`) بقت تشرح السبب في دايلوج بدل ما توديك لطريق مسدود.
- تصحيح الأرقام في رسالة الحماية: كانت «١١» تظهر فراغًا على الجهاز، بقت «11».

## English
- **About is now a clean page any stranger can open.** The pictures, the WANTED poster and the "what we built" section are gone; the name, the owner line, the app card with its version and description, his accounts and the closing line remain.
- **The account badges are the real brand marks**: Instagram, TikTok, Facebook and GitHub, drawn from paths in code, so nothing is fetched at runtime and no image files ship in the package.
- **Fixed browsing "System files".** Tapping "System" in the storage details opened `Android/`, which Android 11+ refuses to any app without All-files access, so the screen could only say the folder cannot be read.
  - "System" no longer opens a folder: it explains that system space is Android itself and offers the phone's storage settings.
  - Any folder that needs All-files access now says so and offers an **Allow all files access** button that opens the permission screen for this app; the folder opens on return.
  - Folders Android keeps shut for every app (`Android/data`, `Android/obb`) explain themselves in a dialog instead of a dead end.
- The protection message used Arabic-Indic digits that rendered as blanks on the phone; they are Latin now.

## التثبيت / Install
يثبّت فوق ١.٨ عادي (نفس مفتاح التوقيع). Installs over 1.8 with the same signing key.
