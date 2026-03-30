package com.sabaa.quiz.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sabaa.quiz.model.GameEnums;
import com.sabaa.quiz.model.SessionModels.QuizQuestion;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
public class AiQuestionService {

    private final ObjectProvider<ChatClient.Builder> chatClientBuilderProvider;
    private final ObjectMapper objectMapper;
    private final SecureRandom random = new SecureRandom();

    public AiQuestionService(ObjectProvider<ChatClient.Builder> chatClientBuilderProvider, ObjectMapper objectMapper) {
        this.chatClientBuilderProvider = chatClientBuilderProvider;
        this.objectMapper = objectMapper;
    }

    public List<QuizQuestion> generateTenQuestions(GameEnums.LanguageOption language, GameEnums.LevelOption level) {
        List<QuizQuestion> result = new ArrayList<>();
        int fallbackStart = random.nextInt(10);
        for (int i = 0; i < 10; i++) {
            QuizQuestion q = generateOne(language, level, i + 1, result, fallbackStart);
            result.add(q);
        }
        return result;
    }

    private QuizQuestion generateOne(
            GameEnums.LanguageOption language,
            GameEnums.LevelOption level,
            int number,
            List<QuizQuestion> existing,
            int fallbackStart
    ) {
        try {
            ChatClient.Builder builder = chatClientBuilderProvider.getIfAvailable();
            if (builder == null) {
                return fallbackQuestion(language, level, number, fallbackStart);
            }
            String avoid = existing.stream().map(QuizQuestion::getContent).reduce((a, b) -> a + " | " + b).orElse("");
            String prompt = """
                    You are an Islamic quiz generator.

                    Generate a multiple choice question.

                    Rules:
                    - Language: %s
                    - Level: %s
                    - Provide:
                      - question
                      - 4 choices
                      - correct answer index
                    - Questions must be based on Quran or authentic Hadith
                    - Keep it simple and clear
                    - Difficulty guidance: %s
                    - Must be different from previous questions: %s
                    - Return STRICT JSON only, no markdown, no code fences, no extra text.

                    Format:
                    {
                      "question": "...",
                      "choices": ["A", "B", "C", "D"],
                      "correctIndex": 1
                    }
                    """.formatted(language.name(), level.name(), difficultyDirective(level), avoid);

            String text = builder.build().prompt().user(prompt).call().content();
            JsonNode node = objectMapper.readTree(sanitizeJson(text));
            String content = node.path("question").asText();
            JsonNode choicesNode = node.path("choices");
            List<String> choices = new ArrayList<>();
            choicesNode.forEach(c -> choices.add(c.asText()));
            int correctIndex = node.path("correctIndex").asInt(0);
            if (content.isBlank() || choices.size() != 4) {
                return fallbackQuestion(language, level, number, fallbackStart);
            }
            return QuizQuestion.builder()
                    .id(UUID.randomUUID().toString())
                    .content(content)
                    .choices(choices)
                    .correctAnswer(Math.max(0, Math.min(3, correctIndex)))
                    .timerSeconds(5 + random.nextInt(16))
                    .answerMode(random.nextBoolean() ? GameEnums.AnswerMode.STANDARD : GameEnums.AnswerMode.SPEED)
                    .build();
        } catch (Exception e) {
            return fallbackQuestion(language, level, number, fallbackStart);
        }
    }

    private String sanitizeJson(String input) {
        String t = input == null ? "" : input.trim();
        if (t.startsWith("```")) {
            int firstNewLine = t.indexOf('\n');
            int lastFence = t.lastIndexOf("```");
            if (firstNewLine > 0 && lastFence > firstNewLine) {
                t = t.substring(firstNewLine + 1, lastFence).trim();
            }
        }
        return t;
    }

    private QuizQuestion fallbackQuestion(
            GameEnums.LanguageOption language,
            GameEnums.LevelOption level,
            int number,
            int fallbackStart
    ) {
        List<FallbackQuestion> bank = fallbackBank(language, level);
        FallbackQuestion q = bank.get((fallbackStart + number - 1) % bank.size());
        int timer = 7 + random.nextInt(11);
        if (language == GameEnums.LanguageOption.ARABIC) {
            q = new FallbackQuestion(
                    "سؤال " + number + ": " + q.question(),
                    q.choices(),
                    q.correctIndex()
            );
        } else if (language == GameEnums.LanguageOption.ENGLISH) {
            q = new FallbackQuestion(
                    "Question " + number + ": " + q.question(),
                    q.choices(),
                    q.correctIndex()
            );
        } else {
            q = new FallbackQuestion(
                    "Question " + number + " : " + q.question(),
                    q.choices(),
                    q.correctIndex()
            );
        }
        return QuizQuestion.builder()
                .id(UUID.randomUUID().toString())
                .content(q.question())
                .choices(q.choices())
                .correctAnswer(q.correctIndex())
                .timerSeconds(timer)
                .answerMode(random.nextBoolean() ? GameEnums.AnswerMode.STANDARD : GameEnums.AnswerMode.SPEED)
                .build();
    }

    private String difficultyDirective(GameEnums.LevelOption level) {
        return switch (level) {
            case CHILD -> "very easy, foundational facts, simple wording";
            case ADULT -> "intermediate, practical knowledge and basic references";
            case MUSLIM_PRO -> "advanced, include context and precise concepts";
            case MUSLIM_PRO_MAX -> "expert, nuanced distinctions, deeper understanding";
            case MUSLIM_PRO_MAX_PLUS -> "very expert, challenging but still verifiable and authentic";
        };
    }

    private List<FallbackQuestion> fallbackBank(GameEnums.LanguageOption language, GameEnums.LevelOption level) {
        boolean hard = switch (level) {
            case MUSLIM_PRO, MUSLIM_PRO_MAX, MUSLIM_PRO_MAX_PLUS -> true;
            default -> false;
        };
        boolean medium = level == GameEnums.LevelOption.ADULT;
        if (language == GameEnums.LanguageOption.ARABIC) {
            if (hard) {
                return List.of(
                        new FallbackQuestion("ما معنى «السبع المثاني» في سورة الحجر غالبًا؟", List.of("السور الطوال", "الفاتحة", "المعوذات", "الناسخ والمنسوخ"), 1),
                        new FallbackQuestion("ما المقصود بالإحسان في حديث جبريل؟", List.of("كثرة الصدقة", "أن تعبد الله كأنك تراه", "ترك الطعام", "السفر للحج"), 1),
                        new FallbackQuestion("أي صحابي اشتهر بلقب «الفاروق»؟", List.of("عمر بن الخطاب", "أبو بكر", "عثمان", "علي"), 0),
                        new FallbackQuestion("ما حكم الوتر عند جمهور العلماء؟", List.of("واجب", "سنة مؤكدة", "فرض عين", "مكروه"), 1),
                        new FallbackQuestion("ما اسم السورة التي لا تبدأ بالبسملة؟", List.of("التوبة", "يونس", "هود", "الأنفال"), 0),
                        new FallbackQuestion("في الزكاة، النصاب في الذهب يقارب:", List.of("20 مثقالاً", "40 مثقالاً", "5 مثاقيل", "100 مثقال"), 0),
                        new FallbackQuestion("ما ترتيب الخلفاء الراشدين الصحيح؟", List.of("أبو بكر ثم عمر ثم عثمان ثم علي", "عمر ثم أبو بكر ثم عثمان ثم علي", "أبو بكر ثم عثمان ثم عمر ثم علي", "علي ثم عثمان ثم عمر ثم أبو بكر"), 0),
                        new FallbackQuestion("أي سورة تُسمى قلب القرآن؟", List.of("يس", "الرحمن", "الملك", "الكهف"), 0),
                        new FallbackQuestion("ما المقصود بسجود السهو؟", List.of("سجود التلاوة", "جبر خلل الصلاة", "سجود الشكر", "قيام الليل"), 1),
                        new FallbackQuestion("في صلاة الجمعة، الخطبة تكون:", List.of("بعد الصلاة", "قبل الصلاة", "عند الشروق", "ليلًا"), 1)
                );
            }
            if (medium) {
                return List.of(
                        new FallbackQuestion("كم عدد أبواب الجنة المذكورة في الحديث؟", List.of("6", "7", "8", "9"), 2),
                        new FallbackQuestion("أي سورة تتحدث عن أهل الكهف؟", List.of("الكهف", "مريم", "الأنبياء", "يس"), 0),
                        new FallbackQuestion("ما معنى الزكاة إجمالًا؟", List.of("الدعاء", "النماء والطهارة", "السفر", "البيع"), 1),
                        new FallbackQuestion("من أول من أسلم من الرجال؟", List.of("أبو بكر", "عمر", "عثمان", "علي"), 0),
                        new FallbackQuestion("كم عدد ركعات صلاة المغرب؟", List.of("2", "3", "4", "5"), 1),
                        new FallbackQuestion("ما اسم ليلة عظيمة في رمضان؟", List.of("ليلة البركة", "ليلة القدر", "ليلة النصف", "ليلة الإسراء"), 1),
                        new FallbackQuestion("ما أول مسجد بُني في الإسلام؟", List.of("المسجد الحرام", "مسجد قباء", "المسجد الأقصى", "المسجد النبوي"), 1),
                        new FallbackQuestion("أي ركن يتعلق بزيارة البيت الحرام؟", List.of("الصلاة", "الحج", "الزكاة", "الشهادة"), 1),
                        new FallbackQuestion("إلى أي مدينة هاجر النبي ﷺ؟", List.of("مكة", "المدينة", "القدس", "الطائف"), 1),
                        new FallbackQuestion("كم عدد الصلوات المفروضة يوميًا؟", List.of("3", "4", "5", "6"), 2)
                );
            }
            return List.of(
                    new FallbackQuestion("ما هي أول سورة في القرآن؟", List.of("الفاتحة", "البقرة", "الإخلاص", "الناس"), 0),
                    new FallbackQuestion("كم عدد أركان الإسلام؟", List.of("3", "4", "5", "6"), 2),
                    new FallbackQuestion("ما اسم نبي الله الذي ابتلعه الحوت؟", List.of("يونس", "موسى", "إبراهيم", "نوح"), 0),
                    new FallbackQuestion("في أي شهر يصوم المسلمون؟", List.of("رمضان", "شوال", "محرم", "ذو القعدة"), 0),
                    new FallbackQuestion("كم عدد الصلوات المفروضة يوميًا؟", List.of("3", "4", "5", "6"), 2),
                    new FallbackQuestion("إلى أي مدينة هاجر النبي ﷺ؟", List.of("مكة", "المدينة", "القدس", "الطائف"), 1),
                    new FallbackQuestion("ما هي قبلة المسلمين؟", List.of("المسجد النبوي", "الكعبة", "الأقصى", "قبة الصخرة"), 1),
                    new FallbackQuestion("من هو أول نبي؟", List.of("آدم", "نوح", "إدريس", "إبراهيم"), 0),
                    new FallbackQuestion("ما اسم الكتاب المنزل على النبي ﷺ؟", List.of("التوراة", "الإنجيل", "الزبور", "القرآن"), 3),
                    new FallbackQuestion("كم عدد أيام الأسبوع؟", List.of("5", "6", "7", "8"), 2)
            );
        }
        if (language == GameEnums.LanguageOption.ENGLISH) {
            if (hard) {
                return List.of(
                        new FallbackQuestion("In common tafsir, 'seven oft-repeated' usually refers to:", List.of("Long surahs", "Al-Fatiha", "Mu'awwidhat", "Abrogated verses"), 1),
                        new FallbackQuestion("Ihsan in the Hadith of Jibril means:", List.of("Giving charity often", "Worship Allah as if you see Him", "Fasting daily", "Traveling for Hajj"), 1),
                        new FallbackQuestion("Who is known as Al-Farooq?", List.of("Umar ibn Al-Khattab", "Abu Bakr", "Uthman", "Ali"), 0),
                        new FallbackQuestion("Witr according to majority scholars is:", List.of("Obligatory", "Emphasized Sunnah", "Fard Ayn", "Disliked"), 1),
                        new FallbackQuestion("Which surah does not begin with Bismillah?", List.of("At-Tawbah", "Yunus", "Hud", "Al-Anfal"), 0),
                        new FallbackQuestion("Gold nisab in zakah is roughly:", List.of("20 mithqal", "40 mithqal", "5 mithqal", "100 mithqal"), 0),
                        new FallbackQuestion("Correct order of Rightly Guided Caliphs:", List.of("Abu Bakr, Umar, Uthman, Ali", "Umar, Abu Bakr, Uthman, Ali", "Abu Bakr, Uthman, Umar, Ali", "Ali, Uthman, Umar, Abu Bakr"), 0),
                        new FallbackQuestion("Which surah is often called the heart of the Quran?", List.of("Ya-Sin", "Ar-Rahman", "Al-Mulk", "Al-Kahf"), 0),
                        new FallbackQuestion("Sujud as-sahw is performed to:", List.of("Recite Quran", "Compensate prayer mistakes", "Thank for blessings", "Start night prayer"), 1),
                        new FallbackQuestion("In Friday prayer, the khutbah occurs:", List.of("After prayer", "Before prayer", "At sunrise", "At midnight"), 1)
                );
            }
            if (medium) {
                return List.of(
                        new FallbackQuestion("How many gates of Jannah are mentioned in hadith?", List.of("6", "7", "8", "9"), 2),
                        new FallbackQuestion("Which surah tells the story of the cave companions?", List.of("Al-Kahf", "Maryam", "Al-Anbiya", "Ya-Sin"), 0),
                        new FallbackQuestion("General meaning of zakah includes:", List.of("Travel", "Growth and purification", "Trade", "Debate"), 1),
                        new FallbackQuestion("First adult male to accept Islam:", List.of("Abu Bakr", "Umar", "Uthman", "Ali"), 0),
                        new FallbackQuestion("How many rak'ahs in Maghrib?", List.of("2", "3", "4", "5"), 1),
                        new FallbackQuestion("Great night in Ramadan is called:", List.of("Night of Blessing", "Laylat al-Qadr", "Mid-Sha'ban night", "Night Journey"), 1),
                        new FallbackQuestion("First mosque built in Islam:", List.of("Masjid al-Haram", "Quba Mosque", "Al-Aqsa", "Prophet's Mosque"), 1),
                        new FallbackQuestion("Which pillar includes visiting the Kaaba?", List.of("Salah", "Hajj", "Zakah", "Shahadah"), 1),
                        new FallbackQuestion("To which city did the Prophet migrate?", List.of("Makkah", "Madinah", "Jerusalem", "Taif"), 1),
                        new FallbackQuestion("How many obligatory daily prayers?", List.of("3", "4", "5", "6"), 2)
                );
            }
            return List.of(
                    new FallbackQuestion("Which surah opens the Quran?", List.of("Al-Fatiha", "Al-Baqara", "Al-Ikhlas", "An-Nas"), 0),
                    new FallbackQuestion("How many pillars of Islam are there?", List.of("3", "4", "5", "6"), 2),
                    new FallbackQuestion("Which prophet was swallowed by a whale?", List.of("Yunus", "Musa", "Ibrahim", "Nuh"), 0),
                    new FallbackQuestion("In which month do Muslims fast?", List.of("Ramadan", "Shawwal", "Muharram", "Dhul-Qadah"), 0),
                    new FallbackQuestion("How many obligatory daily prayers?", List.of("3", "4", "5", "6"), 2),
                    new FallbackQuestion("To which city did the Prophet migrate?", List.of("Makkah", "Madinah", "Jerusalem", "Taif"), 1),
                    new FallbackQuestion("What is the qiblah of Muslims?", List.of("Masjid Nabawi", "Kaaba", "Al-Aqsa", "Dome of the Rock"), 1),
                    new FallbackQuestion("Who is the first prophet?", List.of("Adam", "Nuh", "Idris", "Ibrahim"), 0),
                    new FallbackQuestion("What is the revealed book of Prophet Muhammad?", List.of("Torah", "Gospel", "Psalms", "Quran"), 3),
                    new FallbackQuestion("How many days are in a week?", List.of("5", "6", "7", "8"), 2)
            );
        }
        if (hard) {
            return List.of(
                    new FallbackQuestion("Dans le tafsir classique, les « sept versets répétés » désignent surtout :", List.of("Les sourates longues", "Al-Fatiha", "Les mou'awwidhat", "Les versets abrogés"), 1),
                    new FallbackQuestion("L'ihsan dans le hadith de Jibril signifie :", List.of("Donner beaucoup", "Adorer Allah comme si tu Le voyais", "Jeûner tous les jours", "Voyager au Hajj"), 1),
                    new FallbackQuestion("Quel compagnon est surnommé Al-Farouq ?", List.of("Umar ibn Al-Khattab", "Abu Bakr", "Uthman", "Ali"), 0),
                    new FallbackQuestion("Le witr, selon la majorité des savants, est :", List.of("Obligatoire", "Sunnah fortement recommandée", "Fard ayn", "Détestable"), 1),
                    new FallbackQuestion("Quelle sourate ne commence pas par la basmala ?", List.of("At-Tawbah", "Yunus", "Hud", "Al-Anfal"), 0),
                    new FallbackQuestion("Le nisab de l'or en zakat est environ :", List.of("20 mithqal", "40 mithqal", "5 mithqal", "100 mithqal"), 0),
                    new FallbackQuestion("Ordre correct des califes bien guidés :", List.of("Abu Bakr, Umar, Uthman, Ali", "Umar, Abu Bakr, Uthman, Ali", "Abu Bakr, Uthman, Umar, Ali", "Ali, Uthman, Umar, Abu Bakr"), 0),
                    new FallbackQuestion("Quelle sourate est souvent appelée « cœur du Coran » ?", List.of("Ya-Sin", "Ar-Rahman", "Al-Mulk", "Al-Kahf"), 0),
                    new FallbackQuestion("Le sujoud as-sahw sert à :", List.of("Faire tilawa", "Compenser un oubli en prière", "Remercier après une faveur", "Commencer le qiyam"), 1),
                    new FallbackQuestion("Dans la prière du vendredi, la khutbah se fait :", List.of("Après la prière", "Avant la prière", "Au lever du soleil", "La nuit"), 1)
            );
        }
        if (medium) {
            return List.of(
                    new FallbackQuestion("Combien de portes du Paradis sont mentionnées dans les hadiths ?", List.of("6", "7", "8", "9"), 2),
                    new FallbackQuestion("Quelle sourate raconte les gens de la caverne ?", List.of("Al-Kahf", "Maryam", "Al-Anbiya", "Ya-Sin"), 0),
                    new FallbackQuestion("Le sens général de la zakat est :", List.of("Voyage", "Croissance et purification", "Commerce", "Débat"), 1),
                    new FallbackQuestion("Premier homme adulte converti à l'Islam :", List.of("Abu Bakr", "Umar", "Uthman", "Ali"), 0),
                    new FallbackQuestion("Combien de raka'at dans la prière du Maghrib ?", List.of("2", "3", "4", "5"), 1),
                    new FallbackQuestion("La nuit immense du Ramadan est :", List.of("Nuit de bénédiction", "Laylat al-Qadr", "Nuit du milieu", "Nuit de l'ascension"), 1),
                    new FallbackQuestion("Première mosquée construite en Islam :", List.of("Masjid al-Haram", "Mosquée de Quba", "Al-Aqsa", "Mosquée du Prophète"), 1),
                    new FallbackQuestion("Quel pilier concerne la visite de la Kaaba ?", List.of("Salat", "Hajj", "Zakat", "Shahada"), 1),
                    new FallbackQuestion("Le Prophète a émigré vers :", List.of("Mecque", "Médine", "Jérusalem", "Taif"), 1),
                    new FallbackQuestion("Combien de prières obligatoires par jour ?", List.of("3", "4", "5", "6"), 2)
            );
        }
        return List.of(
                new FallbackQuestion("Quelle sourate ouvre le Coran ?", List.of("Al-Fatiha", "Al-Baqara", "Al-Ikhlas", "An-Nas"), 0),
                new FallbackQuestion("Combien y a-t-il de piliers de l'Islam ?", List.of("3", "4", "5", "6"), 2),
                new FallbackQuestion("Quel prophète a été avalé par un poisson ?", List.of("Yunus", "Moussa", "Ibrahim", "Nuh"), 0),
                new FallbackQuestion("Dans quel mois les musulmans jeûnent-ils ?", List.of("Ramadan", "Chawwal", "Mouharram", "Dhou al-Qi'da"), 0),
                new FallbackQuestion("Combien de prières obligatoires par jour ?", List.of("3", "4", "5", "6"), 2),
                new FallbackQuestion("Vers quelle ville le Prophète a-t-il émigré ?", List.of("Mecque", "Médine", "Jérusalem", "Taif"), 1),
                new FallbackQuestion("Quelle est la qibla des musulmans ?", List.of("Mosquée du Prophète", "Kaaba", "Al-Aqsa", "Dôme du Rocher"), 1),
                new FallbackQuestion("Qui est le premier prophète ?", List.of("Adam", "Nuh", "Idris", "Ibrahim"), 0),
                new FallbackQuestion("Quel est le Livre révélé au Prophète Muhammad ﷺ ?", List.of("Tawrat", "Injil", "Zabur", "Coran"), 3),
                new FallbackQuestion("Combien de jours y a-t-il dans une semaine ?", List.of("5", "6", "7", "8"), 2)
        );
    }

    private record FallbackQuestion(String question, List<String> choices, int correctIndex) {
    }
}
