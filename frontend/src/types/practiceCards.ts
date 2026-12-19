import {BookOpen, type LucideIcon, Shuffle, Target} from "lucide-react";

export interface PracticeCards {
    icon: LucideIcon;
    mode: "subject" | "random" | "weak";   // picks the card colour (practice.css)
    title: string;
    description: string;
    features: string[];
    buttonLabel: string;
    route: string
}

export const practiceCards: PracticeCards[] = [
    {
        icon: BookOpen,
        mode: "subject",
        title: "practiceCards.subject.title",
        description: "practiceCards.subject.description",
        features: ["practiceCards.subject.feature1", "practiceCards.subject.feature2"],
        buttonLabel: "practiceCards.subject.button",
        route: "/practice/subjects",
    },
    {
        icon: Shuffle,
        mode: "random",
        title: "practiceCards.random.title",
        description: "practiceCards.random.description",
        features: ["practiceCards.random.feature1", "practiceCards.random.feature2"],
        buttonLabel: "practiceCards.random.button",
        route: "/practice/random",
    },
    {
        icon: Target,
        mode: "weak",
        title: "practiceCards.weak.title",
        description: "practiceCards.weak.description",
        features: ["practiceCards.weak.feature1", "practiceCards.weak.feature2"],
        buttonLabel: "practiceCards.weak.button",
        route: "/practice/weak",
    },
];
