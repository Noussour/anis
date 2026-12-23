// Consent form for the voice test, Arabic then French. A draft to check, not legal advice: see legal-check.md.
// Fill every yellow blank and delete the "draft" line of each page before printing. Compile from the root of the repository:
//   typst compile --font-path shared/design/fonts docs/voice/consent.typ
#let blank(body) = highlight(fill: rgb("#ffe58a"), extent: 1pt)[\[#body\]]
#let line-to-fill = box(width: 1fr, stroke: (bottom: 0.5pt), height: 1em)
#let choice = box(width: 0.8em, height: 0.8em, stroke: 0.7pt, baseline: 0.1em)

#set page(paper: "a4", margin: (x: 2cm, y: 1.4cm), numbering: "1")
#set text(font: "Readex Pro", size: 10.5pt)
#set par(leading: 0.62em, spacing: 0.75em)
#set list(spacing: 0.6em)
#show heading.where(level: 1): set text(size: 15pt)
#show heading.where(level: 2): set text(size: 11.5pt)
#show heading.where(level: 2): set block(above: 1em, below: 0.55em)

#set document(title: "Anis: consent form for the voice test")

#[
  #set text(lang: "ar", dir: rtl)

  = موافقة على تسجيل الصوت

  مسودة للمراجعة، وليست استشارة قانونية. تُملأ الخانات الصفراء قبل الطباعة.

  «أنيس» تطبيق هاتف يعرض نص القرآن أثناء صلاة التراويح في البيت. نريد أن نعرف هل يستطيع الهاتف أن يتابع صوت القارئ ويحرّك النص وحده. لذلك نحتاج إلى تسجيلات حقيقية.

  == المسؤول عن التسجيلات
  #blank[الاسم واللقب]، #blank[الجامعة أو المؤسسة]، الهاتف أو البريد: #blank[وسيلة الاتصال]

  == ماذا نسجّل؟
  - صوتك وأنت تتلو الفاتحة ومقطعين من القرآن، مدة 10 إلى 15 دقيقة تقريبا. هذه تلاوة للتجربة وليست صلاة.
  - نكتب معها: رمزا مثل P01، والتاريخ، والمقطع، وبُعد الهاتف، وضجيج الغرفة، وهل الصوت منخفض، وما حدث أثناء التسجيل.
  - لا نكتب اسمك مع التسجيل. اسمك على هذه الورقة فقط، وهي محفوظة في مكان آخر. لكن من يعرف صوتك قد يعرفك.
  - لا نحكم على تلاوتك.

  == لماذا؟
  لقياس دقة البرنامج الذي يتابع التلاوة، ثم لنقرر قبل 17 جانفي 2027 هل نضيفه إلى التطبيق. لا نستعمل صوتك لأي غرض آخر: لا لتدريب برنامج، ولا للنشر، ولا داخل التطبيق.

  == من يستطيع أن يسمعه؟
  هؤلاء فقط: #blank[أسماء أعضاء الفريق]. قد ننشر نتائج بالأرقام، من دون أسماء ومن دون أصوات.

  == أين نحفظه؟
  على حاسوب واحد محمي ومشفّر عند #blank[الاسم]. لا نرسله عبر الإنترنت ولا نضعه في أي خدمة على الإنترنت.

  == إلى متى؟
  نحذف كل التسجيلات ونسخها في نهاية المشروع، وعلى أبعد تقدير يوم #blank[التاريخ]، ثم نخبرك. ونحفظ هذه الورقة حتى #blank[التاريخ].

  == هل يمكنك أن تتراجع؟
  نعم، في أي وقت ومن دون ذكر السبب، ولن يترتب على ذلك شيء. يكفي الاتصال هنا: #blank[الاسم ووسيلة الاتصال]. نحذف تسجيلك في اليوم نفسه ونخبرك. ويمكنك أيضا أن تطلب سماع تسجيلك أو نسخة منه.

  المشاركة اختيارية ومن دون مقابل، وهي للبالغين (#blank[السن الأدنى]) فقط.

  == موافقتي
  #choice أوافق على تسجيل صوتي واستعماله كما هو مكتوب أعلاه. \
  #choice أعلم أن التسجيل يتضمن تلاوة للقرآن، وأوافق على ذلك صراحة. \
  #choice أخذت نسخة من هذه الورقة.

  #v(0.4em)
  #grid(columns: (1fr, 1fr), column-gutter: 1.2cm, row-gutter: 1.1em,
    [المشارك، الاسم واللقب: #line-to-fill], [عن الفريق، الاسم واللقب: #line-to-fill],
    [التاريخ: #line-to-fill], [التاريخ: #line-to-fill],
    [الإمضاء: #line-to-fill], [الإمضاء: #line-to-fill],
    [الرمز: #line-to-fill], [])
]

#pagebreak()

#[
  #set text(lang: "fr")

  = Accord pour l'enregistrement de la voix

  Brouillon à relire, sans valeur de conseil juridique. Les cases jaunes sont à remplir avant l'impression.

  Anis est une application de téléphone qui affiche le texte du Coran pendant la prière de tarawih à la maison. Nous voulons savoir si le téléphone peut suivre la voix et faire avancer le texte seul. Pour cela, il nous faut de vrais enregistrements.

  == Responsable des enregistrements
  #blank[Nom et prénom], #blank[université ou établissement], téléphone ou e-mail : #blank[contact]

  == Qu'est-ce qui est enregistré ?
  - Votre voix, quand vous récitez la Fatiha et deux passages du Coran, pendant 10 à 15 minutes environ. C'est une récitation pour un essai, pas une prière.
  - Nous notons aussi : un code comme P01, la date, le passage, la distance du téléphone, le bruit de la pièce, si la voix est basse, et ce qui s'est passé pendant l'enregistrement.
  - Votre nom n'est pas noté avec l'enregistrement. Il figure seulement sur cette feuille, rangée ailleurs. Mais une personne qui connaît votre voix peut vous reconnaître.
  - Nous ne jugeons pas votre récitation.

  == Pourquoi ?
  Pour mesurer la précision du programme qui suit la récitation, puis décider avant le 17 janvier 2027 si nous l'ajoutons à l'application. Votre voix ne sert à rien d'autre : ni à entraîner un programme, ni à être publiée, ni à être mise dans l'application.

  == Qui peut l'écouter ?
  Ces personnes seulement : #blank[noms des membres de l'équipe]. Nous pouvons publier des résultats en chiffres, sans nom et sans voix.

  == Où est-ce gardé ?
  Sur un seul ordinateur, protégé et chiffré, chez #blank[nom]. Nous ne l'envoyons pas par Internet et ne le mettons dans aucun service en ligne.

  == Combien de temps ?
  Nous effaçons tous les enregistrements et leurs copies à la fin du projet, au plus tard le #blank[date], puis nous vous prévenons. Cette feuille est gardée jusqu'au #blank[date].

  == Pouvez-vous changer d'avis ?
  Oui, à tout moment, sans donner de raison et sans conséquence. Il suffit de contacter #blank[nom et contact]. Nous effaçons votre enregistrement le jour même et nous vous le confirmons. Vous pouvez aussi demander à l'écouter ou à en recevoir une copie.

  La participation est libre, non payée et réservée aux adultes (#blank[âge minimum]).

  == Mon accord
  #choice J'accepte que ma voix soit enregistrée et utilisée comme écrit ci-dessus. \
  #choice Je sais que l'enregistrement contient une récitation du Coran, et je l'accepte expressément. \
  #choice J'ai reçu un exemplaire de cette feuille.

  #v(0.4em)
  #grid(columns: (1fr, 1fr), column-gutter: 1.2cm, row-gutter: 1.1em,
    [Participant, nom et prénom : #line-to-fill], [Pour l'équipe, nom et prénom : #line-to-fill],
    [Date : #line-to-fill], [Date : #line-to-fill],
    [Signature : #line-to-fill], [Signature : #line-to-fill],
    [Code : #line-to-fill], [])
]
