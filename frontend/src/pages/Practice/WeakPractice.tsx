import PracticeQuestions from "./PracticeQuestions";

// Weak-areas practice: the server picks the questions the student last
// answered wrong, from all subjects. The round starts as soon as the page opens.
const WeakPractice = () => {
    return <PracticeQuestions mode="weak" />;
};

export default WeakPractice;
