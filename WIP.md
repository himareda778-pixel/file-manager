# WIP 1.5 — الحالة الحقيقية / true state

**آخر تحديث:** ٢٠٢٦-١٢-٢٧ الساعة ٤:١٠ عصرًا (EET).

## الحالة

- **التغيير الأول (العمليات مهام ليها نتيجة): خلص واتأكد.** `FileTask.java` جديد: بيشغّل العملية على thread خاص (`malafaty-file-task`)، وبيرجّع `Result` شايل النجاح أو سبب الفشل، والفشل بيتسجل في `CrashLog` باسم العملية. اتوصل في `BrowserActivity.deleteDialog` و`BrowserActivity.renameDialog` (الحذف وإعادة التسمية بقوا خارج الـmain thread، والسبب بيظهر في رسالة للمستخدم، وفيه «جارٍ التنفيذ…» قبلها).
  - التست: `FileTaskTest` ٤ حالات، كلها PASS — العملية على thread مش الـmain، الـcallback راجع على الـmain looper، الفشل بيرجع برسالته وبيتسجل، والحذف من صف البراوزر بيشتغل والملف بيختفي.
- **التغيير التاني (صفوف الإعدادات معلنة): متعملش.**
- **التغيير التالت (insets في مكان واحد): متعملش.**

مفيش حاجة نص-نص. كل الكود في الفرع ده بيبني ونظيف: `VCODE=21 VNAME=1.5 ./build.sh` → `malafaty-1.5.apk` (١١١٢٣٥ بايت، sha256 `a127b3c0114981b73d97041ee4328e80fc26dae42e3d137844bdaebd5cbca0bb`).
السويت: ٣٢ كلاس، ١٢٣ تست، كلهم أخضر.

## اللي فاضل في ١.٥ (لو المالك عايزه)

2. **الإعدادات صفوف معلنة.** مصفوفة واحدة من أوصاف الصفوف (مفتاح التسمية، النوع، قارئ القيمة، الافتراضي، العمل)، الشاشة تتبني منها، وتست بيلف على المصفوفة ويتأكد إن كل صف ليه تسمية وقيمة وعمل بينفذ من غير استثناء. الملف: `SettingsActivity.java` (`buildPage`).
3. **insets في مكان واحد.** `Ui.applyInsets()` بـ`OnApplyWindowInsetsListener` بدل `statusBarHeight`/`navBarHeight` من الريسورس، يستخدمه كل الأنشطة. الملفات: `Ui.java` + كل الأنشطة اللي بتعمل `Ui.edgeToEdge`.
   - باقي من التغيير الأول (اختياري): `TrashActivity` لسه بتستخدم threads يدوية ونتيجة boolean؛ تحويلها على `FileTask` بيوحّد الشكل لكنها مش بتجمّد الشاشة حالياً.

## إزاي تبني وتختبر

```
cd /workspace/malafaty && VCODE=22 VNAME=1.6 ./build.sh
cd /workspace/malafaty/test && LANG=C.UTF-8 LC_ALL=C.UTF-8 ./run.sh com.ibrahim.malafaty.<Class>
```
- ٢-٣ كلاسات في المرة. **٤ كلاسات في عملية واحدة بتقتل الـJVM (ذاكرة ٩٠٠ ميجا).**
- الأدوات: JDK في `/workspace/sdk/jdk-17.0.21.1+2`، gradle 8.7 في `/workspace/gradle/gradle-8.7/bin/gradle`، نسخة SDK بترتيب Gradle في `/workspace/sdk2`.
- نسخة Android Studio في `/workspace/studio/malafaty` (اتسلّمت زيب لـ١.٢) — محتاجة تتزامن من `app/` لو اتبعت نسخة جديدة.

## قواعد ثابتة متتكسرش

- مفيش دايلوج من غير `Ui.dialogContext(this, th)` (`DialogContextTest` بيفشل لو حصل).
- أي استثناء في صف بيفشّل `SmokeTest` و`FlowTest` (`Ui.guardFailures`).
- مفيش أي حاجة على الشاشة الرئيسية تقول إن التطبيق بايظ. التشخيص جوه «تقرير الأخطاء» في الإعدادات بس.
- كل نص عربي MSA في `S.java` مع مقابله الإنجليزي (`StringsTest`).
- مفيش نشر على GitHub بحاجة فيها بيانات تواصل شخصية.
