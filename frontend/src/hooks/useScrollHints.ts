import { type RefObject, useEffect, useState } from "react";

export interface ScrollHints {
    before: boolean;   // there is more to the left
    after: boolean;    // there is more to the right
}

// Tells on which sides a sideways-scrolling strip has more than it shows, so
// the page can hint at it (see AdminTabs). Measured when the strip scrolls and
// when the strip or anything in it changes size.
export function useScrollHints(stripRef: RefObject<HTMLElement | null>): ScrollHints {
    const [hints, setHints] = useState<ScrollHints>({ before: false, after: false });

    useEffect(() => {
        const strip = stripRef.current;
        if (!strip) return;

        const measure = () => {
            // 1px of slack: browsers round these numbers differently
            const before = strip.scrollLeft > 1;
            const after = strip.scrollLeft + strip.clientWidth < strip.scrollWidth - 1;
            // Same answer, same object: no new render on every scrolled pixel
            setHints(old => old.before === before && old.after === after ? old : { before, after });
        };

        strip.addEventListener("scroll", measure, { passive: true });
        // Also calls measure once at the start. Missing in the test environment.
        const observer = typeof ResizeObserver === "undefined" ? null : new ResizeObserver(measure);
        observer?.observe(strip);
        for (const child of strip.children) observer?.observe(child);

        return () => {
            strip.removeEventListener("scroll", measure);
            observer?.disconnect();
        };
    }, [stripRef]);

    return hints;
}
