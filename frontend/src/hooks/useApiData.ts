import {useEffect, useState} from "react";
import apiClient from "../api/apiClient";

/**
 * Loads data from one GET endpoint, and loads it again when the endpoint
 * changes (e.g. a new week range in the address).
 *
 * @param endpoint     the API path to load
 * @param errorMessage the text to show when loading fails
 * @param initial      the data before anything has loaded (e.g. an empty list)
 * @returns the data, whether it is loading, and the error text ("" when none)
 */
export const useApiData = <T>(endpoint: string, errorMessage: string, initial: T) => {
    const [data, setData] = useState<T>(initial);
    const [isLoading, setIsLoading] = useState(true);
    const [error, setError] = useState("");

    useEffect(() => {
        // An answer that arrives after the endpoint changed (or the page closed)
        // is ignored, so a slow older request can't overwrite a newer one.
        let ignore = false;

        const load = async () => {
            try {
                setIsLoading(true);
                setError("");
                const result = await apiClient<T>(endpoint);
                if (!ignore) setData(result);
            } catch (err) {
                console.error(`Failed to load ${endpoint}:`, err);
                if (!ignore) setError(errorMessage);
            } finally {
                if (!ignore) setIsLoading(false);
            }
        };

        void load();
        return () => {
            ignore = true;
        };
    }, [endpoint, errorMessage]);

    return {data, isLoading, error};
};
