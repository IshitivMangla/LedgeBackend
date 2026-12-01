package com.ledge.operations.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "employees")
public class Employee {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "employee_code", nullable = false, length = 40)
    private String employeeCode;

    @Column(name = "full_name", nullable = false, length = 160)
    private String fullName;

    @Column(length = 80)
    private String department;

    @Column(length = 80)
    private String designation;

    @Column(name = "joining_date", nullable = false)
    private LocalDate joiningDate;

    @Column(name = "basic_salary", nullable = false, precision = 19, scale = 4)
    private BigDecimal basicSalary = BigDecimal.ZERO;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal hra = BigDecimal.ZERO;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal allowances = BigDecimal.ZERO;

    @Column(name = "pf_rate", nullable = false, precision = 7, scale = 4)
    private BigDecimal pfRate = new BigDecimal("12.0000");

    @Column(name = "esi_rate", nullable = false, precision = 7, scale = 4)
    private BigDecimal esiRate = new BigDecimal("0.7500");

    @Column(name = "professional_tax", nullable = false, precision = 19, scale = 4)
    private BigDecimal professionalTax = new BigDecimal("200.0000");

    @Column(nullable = false)
    private boolean active = true;

    public Long getId() { return id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getEmployeeCode() { return employeeCode; }
    public void setEmployeeCode(String employeeCode) { this.employeeCode = employeeCode; }
    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }
    public String getDepartment() { return department; }
    public void setDepartment(String department) { this.department = department; }
    public String getDesignation() { return designation; }
    public void setDesignation(String designation) { this.designation = designation; }
    public LocalDate getJoiningDate() { return joiningDate; }
    public void setJoiningDate(LocalDate joiningDate) { this.joiningDate = joiningDate; }
    public BigDecimal getBasicSalary() { return basicSalary; }
    public void setBasicSalary(BigDecimal basicSalary) { this.basicSalary = basicSalary; }
    public BigDecimal getHra() { return hra; }
    public void setHra(BigDecimal hra) { this.hra = hra; }
    public BigDecimal getAllowances() { return allowances; }
    public void setAllowances(BigDecimal allowances) { this.allowances = allowances; }
    public BigDecimal getPfRate() { return pfRate; }
    public void setPfRate(BigDecimal pfRate) { this.pfRate = pfRate; }
    public BigDecimal getEsiRate() { return esiRate; }
    public void setEsiRate(BigDecimal esiRate) { this.esiRate = esiRate; }
    public BigDecimal getProfessionalTax() { return professionalTax; }
    public void setProfessionalTax(BigDecimal professionalTax) { this.professionalTax = professionalTax; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
}
