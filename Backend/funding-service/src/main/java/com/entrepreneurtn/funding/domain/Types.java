package com.entrepreneurtn.funding.domain;

public final class Types {
    private Types() {}
    public enum ProjectType { INDIVIDUEL, SOCIETE, STARTUP }
    public enum Kind { GRANT, LOAN, MICROCREDIT, EQUITY, GUARANTEE }
    public enum Status { DRAFT, SUBMITTED, ACCEPTED, REJECTED, WITHDRAWN }
}
