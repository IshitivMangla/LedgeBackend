package com.ledge.inventory.service;

import com.ledge.company.domain.Company;
import com.ledge.company.domain.FinancialYear;
import com.ledge.company.repository.BranchRepository;
import com.ledge.company.service.CompanyInitializer;
import com.ledge.inventory.domain.Unit;
import com.ledge.inventory.domain.Warehouse;
import com.ledge.inventory.repository.UnitRepository;
import com.ledge.inventory.repository.WarehouseRepository;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Component
@Order(2)
public class InventoryCompanyInitializer implements CompanyInitializer {
    private final UnitRepository unitRepository;
    private final WarehouseRepository warehouseRepository;
    private final BranchRepository branchRepository;

    public InventoryCompanyInitializer(
            UnitRepository unitRepository,
            WarehouseRepository warehouseRepository,
            BranchRepository branchRepository
    ) {
        this.unitRepository = unitRepository;
        this.warehouseRepository = warehouseRepository;
        this.branchRepository = branchRepository;
    }

    @Override
    @Transactional
    public void initializeForNewCompany(Company company, FinancialYear initialYear) {
        Long cid = company.getId();
        List<String[]> units = List.of(
                new String[]{"NOS", "Numbers", "NOS", "0"},
                new String[]{"PCS", "Pieces", "PCS", "0"},
                new String[]{"KGS", "Kilograms", "KGS", "3"},
                new String[]{"LTR", "Litres", "LTR", "3"},
                new String[]{"BOX", "Boxes", "BOX", "0"},
                new String[]{"MTR", "Metres", "MTR", "2"}
        );
        for (String[] u : units) {
            Unit unit = new Unit();
            unit.setCompanyId(cid);
            unit.setCode(u[0]);
            unit.setName(u[1]);
            unit.setUqc(u[2]);
            unit.setDecimalPlaces(Integer.parseInt(u[3]));
            unitRepository.save(unit);
        }

        Long hoId = branchRepository.findFirstByCompanyIdAndHeadOfficeTrue(cid)
                .map(b -> b.getId())
                .orElse(null);

        Warehouse main = new Warehouse();
        main.setCompanyId(cid);
        main.setBranchId(hoId);
        main.setCode("MAIN");
        main.setName("Main Godown");
        main.setAddress(company.getBusinessAddress());
        main.setDefault(true);
        warehouseRepository.save(main);
    }
}
