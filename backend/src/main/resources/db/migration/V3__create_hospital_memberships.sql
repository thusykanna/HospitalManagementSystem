CREATE TABLE hospital_memberships (
    user_id UUID NOT NULL REFERENCES users(id),
    hospital_id UUID NOT NULL,
    role VARCHAR(30) NOT NULL,
    doctor_id UUID,
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    PRIMARY KEY (user_id, hospital_id, role),

    CONSTRAINT valid_staff_role
        CHECK (
            role IN (
                'RECEPTIONIST',
                'DOCTOR',
                'HOSPITAL_ADMIN'
            )
        ),

    CONSTRAINT valid_doctor_membership
        CHECK (
            (role = 'DOCTOR' AND doctor_id IS NOT NULL)
            OR
            (role <> 'DOCTOR' AND doctor_id IS NULL)
        )
);

CREATE INDEX hospital_memberships_hospital_index
    ON hospital_memberships (hospital_id);