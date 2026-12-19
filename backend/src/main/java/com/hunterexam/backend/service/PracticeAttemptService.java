package com.hunterexam.backend.service;

import com.hunterexam.backend.dto.QuestionResponse;
import com.hunterexam.backend.dto.PracticeAnswerResponse;
import com.hunterexam.backend.dto.PracticeFinishResponse;
import com.hunterexam.backend.dto.PracticeStartResponse;
import com.hunterexam.backend.entity.Attempt;
import com.hunterexam.backend.entity.AttemptQuestion;
import com.hunterexam.backend.entity.AttemptType;
import com.hunterexam.backend.entity.Question;
import com.hunterexam.backend.entity.Subject;
import com.hunterexam.backend.entity.User;
import com.hunterexam.backend.exception.ConflictException;
import com.hunterexam.backend.exception.NotFoundException;
import com.hunterexam.backend.repository.AttemptQuestionRepository;
import com.hunterexam.backend.repository.AttemptRepository;
import com.hunterexam.backend.repository.QuestionRepository;
import com.hunterexam.backend.repository.SubjectRepository;
import com.hunterexam.backend.repository.UserRepository;
import com.hunterexam.backend.repository.projection.CountedAnswer;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Practice rounds stored per question: start a round, answer one
 * question at a time (checked on the server), finish the round.
 * <p>
 * A round covers one subject ({@link #start}) or, for random practice,
 * up to {@value #RANDOM_ROUND_SIZE} questions picked by the server from the
 * whole bank ({@link #startRandom}). Both kinds share the same lifecycle and
 * the same rules: one open round per student, and answers saved as they are
 * given.
 */
@Service
public class PracticeAttemptService {

    // The round types this service handles. Mock exams are not included.
    private static final Set<AttemptType> PRACTICE_TYPES =
            Set.of(AttemptType.SUBJECT_PRACTICE, AttemptType.RANDOM_PRACTICE,
                    AttemptType.WEAK_PRACTICE);

    /**
     * How many questions a random round has when the bank has that many:
     * enough for a real round, few enough to finish in one sitting. A smaller
     * bank gives a shorter round.
     */
    private static final int RANDOM_ROUND_SIZE = 20;

    /**
     * The most questions a weak-areas round has: the same size as a random
     * round. A student with fewer weak questions gets a shorter round.
     */
    private static final int WEAK_ROUND_SIZE = RANDOM_ROUND_SIZE;

    private final AttemptRepository attemptRepository;
    private final AttemptQuestionRepository attemptQuestionRepository;
    private final QuestionRepository questionRepository;
    private final SubjectRepository subjectRepository;
    private final UserRepository userRepository;

    public PracticeAttemptService(
            AttemptRepository attemptRepository,
            AttemptQuestionRepository attemptQuestionRepository,
            QuestionRepository questionRepository,
            SubjectRepository subjectRepository,
            UserRepository userRepository
    ) {
        this.attemptRepository = attemptRepository;
        this.attemptQuestionRepository = attemptQuestionRepository;
        this.questionRepository = questionRepository;
        this.subjectRepository = subjectRepository;
        this.userRepository = userRepository;
    }

    /**
     * Starts a practice round with all questions of one subject, in random
     * order.
     * <p>
     * Creates the round and one {@link AttemptQuestion} row per question, then
     * returns the questions without their correct answers. The order is
     * shuffled once, at start: the rows keep it, so it stays the same for the
     * whole round, while the next round gets a new order.
     *
     * @param subjectId the subject to practise
     * @param email     email of the logged-in user
     * @return the round's id and its questions
     */
    @Transactional
    public PracticeStartResponse start(Long subjectId, String email) {

        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new NotFoundException("User not found"));

        Subject subject = subjectRepository.findById(subjectId)
                .orElseThrow(() -> new NotFoundException("Subject not found with ID: " + subjectId));

        List<Question> questions = new ArrayList<>(questionRepository.findBySubjectId(subjectId));
        if (questions.isEmpty()) {
            throw new ConflictException("This subject has no questions yet.");
        }
        Collections.shuffle(questions);

        return openRound(user, AttemptType.SUBJECT_PRACTICE, questions, subject.getName());
    }

    /**
     * Starts a random practice round: questions from all subjects.
     * <p>
     * The server picks the questions ({@link #selectRandomQuestions}), so the
     * client never chooses them and never sees the correct answers. An empty
     * bank is a conflict, the same as a subject with no questions.
     *
     * @param email email of the logged-in user
     * @return the round's id and its questions; {@code subjectName} is null,
     * because a random round mixes subjects
     */
    @Transactional
    public PracticeStartResponse startRandom(String email) {

        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new NotFoundException("User not found"));

        List<Question> questions = selectRandomQuestions();
        if (questions.isEmpty()) {
            throw new ConflictException("There are no questions to practise yet.");
        }

        return openRound(user, AttemptType.RANDOM_PRACTICE, questions, null);
    }

    /**
     * Starts a weak-areas round: the questions the student last answered
     * wrong ({@link #selectWeakQuestionIds}), from all subjects.
     * <p>
     * A student with no weak questions (no results yet, or every answered
     * question mastered) gets a conflict, the same as an empty bank, so the
     * page can show a message instead of an empty round.
     *
     * @param email email of the logged-in user
     * @return the round's id and its questions; {@code subjectName} is null,
     * because a weak-areas round mixes subjects
     */
    @Transactional
    public PracticeStartResponse startWeak(String email) {

        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new NotFoundException("User not found"));

        List<Long> weakIds = selectWeakQuestionIds(attemptQuestionRepository.findCountedAnswers(user));

        // findAllById returns the questions in any order: put them back in
        // the picked (random) order.
        Map<Long, Question> byId = questionRepository.findAllById(weakIds).stream()
                .collect(Collectors.toMap(Question::getId, question -> question));
        List<Question> questions = weakIds.stream()
                .map(byId::get)
                .filter(question -> question != null)
                .toList();

        if (questions.isEmpty()) {
            throw new ConflictException("There are no weak questions to practise.");
        }

        return openRound(user, AttemptType.WEAK_PRACTICE, questions, null);
    }

    /**
     * Opens a round: closes any earlier practice round the student left
     * running, saves the new round with one {@link AttemptQuestion} row per
     * question (in the order they are given), and returns the questions
     * without their correct answers.
     * <p>
     * The caller has already checked that there is at least one question, so
     * a round is never opened (and no earlier round closed) for an empty bank.
     *
     * @param user        the student
     * @param type        SUBJECT_PRACTICE, RANDOM_PRACTICE or WEAK_PRACTICE
     * @param questions   the round's questions, in the order to show them
     * @param subjectName the subject's name, or null for a mixed round
     * @return the round's id and its questions
     */
    private PracticeStartResponse openRound(User user, AttemptType type,
                                            List<Question> questions, String subjectName) {

        // One open practice round per student: close any earlier round that
        // was left without finishing (tab closed, lost connection, ...).
        // No timer needed: starting a new round is what closes the old one.
        for (Attempt leftRound : attemptRepository.findByUserAndFinishedAtIsNullAndTypeIn(user, PRACTICE_TYPES)) {
            close(leftRound);
        }

        Attempt attempt = attemptRepository.save(new Attempt(user, type, LocalDateTime.now()));

        List<AttemptQuestion> rows = new ArrayList<>();
        for (int position = 0; position < questions.size(); position++) {
            rows.add(new AttemptQuestion(attempt, questions.get(position), position));
        }
        attemptQuestionRepository.saveAll(rows);

        List<QuestionResponse> questionDtos = questions.stream()
                .map(this::toQuestionResponse)
                .toList();

        return new PracticeStartResponse(attempt.getId(), subjectName, questionDtos);
    }

    /**
     * Picks up to {@value #RANDOM_ROUND_SIZE} questions at random from the
     * whole bank, without duplicates, in random order.
     * <p>
     * The questions of each subject are shuffled, and so is the order of the
     * subjects, before {@link #takeRoundRobin} picks from them. Shuffling the
     * subjects matters: the slots left after one question per subject go to
     * the first subjects in the list, so without it the same subjects would
     * get the extra questions in every round. The picked questions are
     * shuffled once more, so the student sees them in a random order.
     *
     * @return the chosen questions, or an empty list when the bank is empty
     */
    private List<Question> selectRandomQuestions() {

        List<Question> bank = questionRepository.findAllWithSubject();
        if (bank.isEmpty()) {
            return List.of();
        }

        Map<Long, List<Question>> bySubject = new LinkedHashMap<>();
        for (Question question : bank) {
            bySubject.computeIfAbsent(question.getSubject().getId(), id -> new ArrayList<>())
                    .add(question);
        }
        List<List<Question>> subjects = new ArrayList<>(bySubject.values());
        subjects.forEach(Collections::shuffle);
        Collections.shuffle(subjects);

        List<Question> chosen = takeRoundRobin(subjects, RANDOM_ROUND_SIZE);
        Collections.shuffle(chosen);
        return chosen;
    }

    /**
     * Picks the questions for a weak-areas round: up to
     * {@value #WEAK_ROUND_SIZE} of the student's weak questions, at random.
     * <p>
     * A question is weak when the student's latest counted answer to it is
     * wrong: the opposite of mastered on the Statistics page, using the same
     * answers and the same "latest answer" rule. Questions the student has
     * never answered are not weak, because nothing is known about them yet.
     * <p>
     * The weak questions are shuffled before the round is cut to size, so a
     * subject with many weak questions gets more of the round.
     *
     * @param answers the student's counted answers, oldest first
     * @return the weak questions' ids in random order, or an empty list when
     * the student has none
     */
    static List<Long> selectWeakQuestionIds(List<CountedAnswer> answers) {

        List<Long> weak = new ArrayList<>();
        for (CountedAnswer latest : StatisticsService.latestAnswerPerQuestion(answers).values()) {
            if (!latest.isCorrect()) {
                weak.add(latest.questionId());
            }
        }

        Collections.shuffle(weak);
        return weak.size() > WEAK_ROUND_SIZE ? new ArrayList<>(weak.subList(0, WEAK_ROUND_SIZE)) : weak;
    }

    /**
     * Takes up to {@code max} questions from the groups, one group at a time
     * in turn: the first question of every group, then the second of every
     * group, and so on. A group with many questions can't fill the round
     * alone, and every group is represented while there are slots left.
     * <p>
     * The groups are walked in the order given, and each group's questions in
     * their order, so the caller decides who comes first: when the round fills
     * up part-way through a pass, the groups early in the list got one
     * question more. A group that runs out is skipped.
     *
     * @param groups the questions, grouped (e.g. per subject)
     * @param max    the most questions to take
     * @return the taken questions, in the order they were taken
     */
    private static List<Question> takeRoundRobin(List<List<Question>> groups, int max) {

        List<Question> chosen = new ArrayList<>();
        for (int position = 0; chosen.size() < max; position++) {
            boolean pickedAny = false;
            for (List<Question> group : groups) {
                if (position >= group.size()) {
                    continue;
                }
                chosen.add(group.get(position));
                pickedAny = true;
                if (chosen.size() == max) {
                    break;
                }
            }
            if (!pickedAny) {
                break; // every group has run out
            }
        }
        return chosen;
    }

    /**
     * Checks and saves one answer.
     * <p>
     * The round must belong to the user and still be running, the question must
     * be part of the round and not answered already.
     *
     * @param attemptId    the round
     * @param questionId   the question being answered
     * @param chosenOption the chosen letter, "A"–"D" (validated by the DTO)
     * @param email        email of the logged-in user
     * @return correct or not, the correct letter, and the explanation
     */
    @Transactional
    public PracticeAnswerResponse answer(Long attemptId, Long questionId,
                                         String chosenOption, String email) {

        Attempt attempt = findOwnRunningAttempt(attemptId, email);

        AttemptQuestion row = attemptQuestionRepository
                .findByAttemptIdAndQuestionId(attempt.getId(), questionId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Question " + questionId + " is not part of this round."));

        if (row.isAnswered()) {
            throw new ConflictException("This question has already been answered.");
        }

        Question question = row.getQuestion();
        String correctOption = correctOptionOf(question);
        boolean correct = correctOption.equals(chosenOption);
        LocalDateTime now = LocalDateTime.now();

        row.recordAnswer(chosenOption, correct, now);
        attemptQuestionRepository.save(row);

        return new PracticeAnswerResponse(correct, correctOption, question.getExplanation());
    }

    /**
     * Finishes a practice round and returns its totals, counted from the saved answers.
     * <p>
     * {@code totalQuestions} is the number of questions in the round and
     * {@code answeredQuestions} how many of them were answered, so the page can
     * show e.g. "3 of 7 answered, 2 correct".
     *
     * @param attemptId the round
     * @param email     email of the logged-in user
     * @return correct, answered and total questions
     */
    @Transactional
    public PracticeFinishResponse finish(Long attemptId, String email) {

        Attempt attempt = findOwnRunningAttempt(attemptId, email);
        return close(attempt);
    }

    /**
     * Closes a round: sets {@code finishedAt} and counts the totals from the
     * saved answers. Used by {@link #finish} and by
     * {@link #start} for rounds that were left without finishing.
     */
    private PracticeFinishResponse close(Attempt attempt) {
        attempt.setFinishedAt(LocalDateTime.now());
        attemptRepository.save(attempt);

        List<AttemptQuestion> rows = attemptQuestionRepository.findByAttemptIdOrderByPosition(attempt.getId());
        long total = rows.size();
        long answered = rows.stream().filter(AttemptQuestion::isAnswered).count();
        long correct = rows.stream().filter(row -> Boolean.TRUE.equals(row.getCorrect())).count();

        return new PracticeFinishResponse(correct, answered, total);
    }

    /**
     * Loads a round and checks that it is the user's own and still running.
     */
    private Attempt findOwnRunningAttempt(Long attemptId, String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new NotFoundException("User not found"));

        Attempt attempt = attemptRepository.findById(attemptId)
                .orElseThrow(() -> new NotFoundException(
                        "Practice round not found with ID: " + attemptId));

        if (!attempt.getUser().getId().equals(user.getId())) {
            throw new AccessDeniedException("You do not own this practice round.");
        }
        if (attempt.isFinished()) {
            throw new ConflictException("This practice round has already been finished.");
        }
        return attempt;
    }

    /**
     * The correct option as a letter (A–D).
     * <p>
     * {@code Question.correctAnswer} stores the letter directly.
     */
    private String correctOptionOf(Question question) {
        return question.getCorrectAnswer();
    }

    // Leaves out correctAnswer and explanation on purpose.
    private QuestionResponse toQuestionResponse(Question question) {
        return new QuestionResponse(
                question.getId(),
                question.getQuestionText(),
                question.getOptionA(),
                question.getOptionB(),
                question.getOptionC(),
                question.getOptionD(),
                question.getImageUrl()
        );
    }
}
