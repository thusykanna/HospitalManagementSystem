CREATE TABLE hospitals (
    id UUID PRIMARY KEY,
    name VARCHAR(150) NOT NULL CHECK (btrim(name) <> ''),
    time_zone VARCHAR(80) NOT NULL CHECK (btrim(time_zone) <> '')
);

CREATE TABLE departments (
    id UUID PRIMARY KEY,
    hospital_id UUID NOT NULL REFERENCES hospitals(id),
    name VARCHAR(100) NOT NULL CHECK (btrim(name) <> ''),
    UNIQUE (hospital_id, id)
);

CREATE UNIQUE INDEX departments_hospital_name
    ON departments (hospital_id, lower(btrim(name)));

CREATE TABLE doctors (
    id UUID PRIMARY KEY,
    display_name VARCHAR(150) NOT NULL CHECK (btrim(display_name) <> '')
);

CREATE TABLE doctor_assignments (
    hospital_id UUID NOT NULL,
    department_id UUID NOT NULL,
    doctor_id UUID NOT NULL REFERENCES doctors(id),
    PRIMARY KEY (hospital_id, department_id, doctor_id),
    FOREIGN KEY (hospital_id, department_id) REFERENCES departments(hospital_id, id)
);

CREATE INDEX assignments_doctor ON doctor_assignments (doctor_id, hospital_id);
