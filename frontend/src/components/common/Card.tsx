import * as React from "react";
import "../../styles/card.css";

interface CardProps {
    title: string;
    /** A key number shown on the title line, after the title. */
    value?: React.ReactNode;
    children: React.ReactNode;
}

const Card = ({ title, value, children }: CardProps) => {
    return (
        <div className="card">
            <h3 className="card-title">
                {title}
                {value !== undefined && <span className="card-title-value">{value}</span>}
            </h3>

            <div className="card-content">
                {children}
            </div>
        </div>
    );
};

export default Card;