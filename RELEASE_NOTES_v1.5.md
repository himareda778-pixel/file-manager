# ملفاتي 1.5

- الحذف وإعادة التسمية بقوا خارج الـmain thread: العملية بتشتغل في مهمة ليها نتيجة، والشاشة بتفضل مستجيبة.
- لو العملية فشلت، سبب الفشل بيظهر للمستخدم في رسالة، وبيتسجل في تقرير الأخطاء باسم العملية. مفيش فشل صامت.
- رسالة «جارٍ التنفيذ…» بتظهر قبل بدء العملية.

## English
- Delete and rename now run off the main thread: the work runs as a task that carries its own result, and the screen stays responsive.
- When an operation fails, the reason is shown to the user and recorded in the error report under the operation's name. Nothing fails silently.
- A "Working…" message appears before the operation starts.
