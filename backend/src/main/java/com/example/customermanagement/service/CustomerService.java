package com.example.customermanagement.service;

import java.io.InputStream;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.Types;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;

import com.example.customermanagement.dto.AddressRequest;
import com.example.customermanagement.dto.AddressResponse;
import com.example.customermanagement.dto.BulkImportResponse;
import com.example.customermanagement.dto.CustomerRequest;
import com.example.customermanagement.dto.CustomerResponse;
import com.example.customermanagement.dto.CustomerSummaryResponse;
import com.example.customermanagement.dto.FamilyMemberResponse;
import com.example.customermanagement.exception.BadRequestException;
import com.example.customermanagement.exception.ResourceNotFoundException;
import com.example.customermanagement.model.City;
import com.example.customermanagement.model.Country;
import com.example.customermanagement.model.Customer;
import com.example.customermanagement.model.CustomerAddress;
import com.example.customermanagement.model.CustomerMobileNumber;
import com.example.customermanagement.repository.CityRepository;
import com.example.customermanagement.repository.CountryRepository;
import com.example.customermanagement.repository.CustomerRepository;
import com.github.pjfanning.xlsx.StreamingReader;

@Service
public class CustomerService {

    private static final int BULK_BATCH_SIZE = 2000;

    private final CustomerRepository customerRepository;
    private final CityRepository cityRepository;
    private final CountryRepository countryRepository;
    private final JdbcTemplate jdbcTemplate;
    private final TransactionTemplate transactionTemplate;

    public CustomerService(
            CustomerRepository customerRepository,
            CityRepository cityRepository,
            CountryRepository countryRepository,
            JdbcTemplate jdbcTemplate,
            TransactionTemplate transactionTemplate
    ) {
        this.customerRepository = customerRepository;
        this.cityRepository = cityRepository;
        this.countryRepository = countryRepository;
        this.jdbcTemplate = jdbcTemplate;
        this.transactionTemplate = transactionTemplate;
    }

    @Transactional(readOnly = true)
    public Page<CustomerSummaryResponse> listCustomers(int page, int size, String search) {
        Pageable pageable = PageRequest.of(page, size);
        return customerRepository.search(search, pageable)
                .map(c -> new CustomerSummaryResponse(c.getId(), c.getName(), c.getDateOfBirth(), c.getNicNumber()));
    }

    @Transactional(readOnly = true)
    public CustomerResponse getCustomer(Long id) {
        Customer customer = customerRepository.findDetailedById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Customer not found"));
        return toResponse(customer);
    }

    @Transactional
    public CustomerResponse createCustomer(CustomerRequest request) {
        String nic = clean(request.getNicNumber());
        if (customerRepository.existsByNicNumber(nic)) {
            throw new BadRequestException("NIC number already exists");
        }

        Customer customer = new Customer();
        applyToEntity(customer, request, null);
        Customer saved = customerRepository.save(customer);
        Customer detailed = customerRepository.findDetailedById(saved.getId()).orElse(saved);
        return toResponse(detailed);
    }

    @Transactional
    public CustomerResponse updateCustomer(Long id, CustomerRequest request) {
        Customer customer = customerRepository.findDetailedById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Customer not found"));

        String nic = clean(request.getNicNumber());
        if (customerRepository.existsByNicNumberAndIdNot(nic, id)) {
            throw new BadRequestException("NIC number already exists");
        }

        applyToEntity(customer, request, id);
        Customer saved = customerRepository.save(customer);
        Customer detailed = customerRepository.findDetailedById(saved.getId()).orElse(saved);
        return toResponse(detailed);
    }

    public BulkImportResponse bulkCreate(MultipartFile file) {
        return processBulk(file, false);
    }

    public BulkImportResponse bulkUpsert(MultipartFile file) {
        return processBulk(file, true);
    }

    private void applyToEntity(Customer customer, CustomerRequest request, Long customerId) {
        customer.setName(clean(request.getName()));
        customer.setDateOfBirth(request.getDateOfBirth());
        customer.setNicNumber(clean(request.getNicNumber()));

        List<Long> familyMemberIds = request.getFamilyMemberIds() == null ? List.of() : request.getFamilyMemberIds();
        if (customerId != null && familyMemberIds.stream().anyMatch(id -> Objects.equals(id, customerId))) {
            throw new BadRequestException("Customer cannot be a family member of self");
        }

        Set<Customer> familyMembers = resolveFamilyMembers(familyMemberIds);
        Map<String, City> cityByName = resolveCities(extractDistinctValues(request.getAddresses(), AddressRequest::getCity));
        Map<String, Country> countryByName = resolveCountries(extractDistinctValues(request.getAddresses(), AddressRequest::getCountry));

        customer.getMobileNumbers().clear();
        if (request.getMobileNumbers() != null) {
            request.getMobileNumbers().stream()
                    .filter(Objects::nonNull)
                    .map(this::clean)
                    .filter(value -> !value.isBlank())
                    .distinct()
                    .forEach(number -> {
                        CustomerMobileNumber mobileNumber = new CustomerMobileNumber();
                        mobileNumber.setCustomer(customer);
                        mobileNumber.setMobileNumber(number);
                        customer.getMobileNumbers().add(mobileNumber);
                    });
        }

        customer.getAddresses().clear();
        if (request.getAddresses() != null) {
            for (AddressRequest addressRequest : request.getAddresses()) {
                if (addressRequest == null) {
                    continue;
                }
                String line1 = clean(addressRequest.getAddressLine1());
                String line2 = clean(addressRequest.getAddressLine2());
                String cityName = clean(addressRequest.getCity());
                String countryName = clean(addressRequest.getCountry());

                boolean hasAnyValue = !line1.isBlank() || !line2.isBlank() || !cityName.isBlank() || !countryName.isBlank();
                if (!hasAnyValue) {
                    continue;
                }

                if (line1.isBlank() || cityName.isBlank() || countryName.isBlank()) {
                    throw new BadRequestException("Each address must include Address Line 1, City, and Country");
                }

                CustomerAddress address = new CustomerAddress();
                address.setCustomer(customer);
                address.setAddressLine1(line1);
                address.setAddressLine2(line2.isBlank() ? null : line2);
                address.setCity(cityByName.get(normalizeKey(cityName)));
                address.setCountry(countryByName.get(normalizeKey(countryName)));
                customer.getAddresses().add(address);
            }
        }

        customer.getFamilyMembers().clear();
        customer.getFamilyMembers().addAll(familyMembers);
    }

    private Set<Customer> resolveFamilyMembers(List<Long> familyMemberIds) {
        if (familyMemberIds == null || familyMemberIds.isEmpty()) {
            return new LinkedHashSet<>();
        }

        List<Customer> members = customerRepository.findAllById(familyMemberIds.stream().distinct().toList());
        if (members.size() != familyMemberIds.stream().distinct().count()) {
            throw new BadRequestException("One or more family members were not found");
        }
        return new LinkedHashSet<>(members);
    }

    private Set<String> extractDistinctValues(List<AddressRequest> addresses, java.util.function.Function<AddressRequest, String> getter) {
        if (addresses == null || addresses.isEmpty()) {
            return Set.of();
        }
        return addresses.stream()
                .filter(Objects::nonNull)
                .map(getter)
                .filter(Objects::nonNull)
                .map(this::clean)
                .filter(value -> !value.isBlank())
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    private Map<String, City> resolveCities(Set<String> cityNames) {
        if (cityNames.isEmpty()) {
            return Map.of();
        }

        Set<String> normalizedNames = cityNames.stream().map(this::normalizeKey).collect(Collectors.toSet());
        Map<String, City> cityByNormalized = cityRepository.findByNormalizedNames(normalizedNames).stream()
                .collect(Collectors.toMap(c -> normalizeKey(c.getName()), c -> c, (a, b) -> a));

        List<City> toCreate = cityNames.stream()
                .filter(name -> !cityByNormalized.containsKey(normalizeKey(name)))
                .map(City::new)
                .toList();

        if (!toCreate.isEmpty()) {
            List<City> created = cityRepository.saveAll(toCreate);
            for (City city : created) {
                cityByNormalized.put(normalizeKey(city.getName()), city);
            }
        }

        return cityByNormalized;
    }

    private Map<String, Country> resolveCountries(Set<String> countryNames) {
        if (countryNames.isEmpty()) {
            return Map.of();
        }

        Set<String> normalizedNames = countryNames.stream().map(this::normalizeKey).collect(Collectors.toSet());
        Map<String, Country> countryByNormalized = countryRepository.findByNormalizedNames(normalizedNames).stream()
                .collect(Collectors.toMap(c -> normalizeKey(c.getName()), c -> c, (a, b) -> a));

        List<Country> toCreate = countryNames.stream()
                .filter(name -> !countryByNormalized.containsKey(normalizeKey(name)))
                .map(Country::new)
                .toList();

        if (!toCreate.isEmpty()) {
            List<Country> created = countryRepository.saveAll(toCreate);
            for (Country country : created) {
                countryByNormalized.put(normalizeKey(country.getName()), country);
            }
        }

        return countryByNormalized;
    }

    private BulkImportResponse processBulk(MultipartFile file, boolean upsert) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("Excel file is required");
        }

        long processed = 0;
        long created = 0;
        long updated = 0;
        long failed = 0;

        List<BulkRow> batch = new ArrayList<>(BULK_BATCH_SIZE);

        try (InputStream inputStream = file.getInputStream();
             Workbook workbook = StreamingReader.builder()
                     .rowCacheSize(200)
                     .bufferSize(4096)
                     .open(inputStream)) {

            Sheet sheet = workbook.getSheetAt(0);
            java.util.Iterator<Row> rowIterator = sheet.iterator();
            if (!rowIterator.hasNext()) {
                throw new BadRequestException("Excel file is empty");
            }

            Map<String, Integer> header = buildHeaderIndex(rowIterator.next());
            int rowNumber = 1;
            while (rowIterator.hasNext()) {
                rowNumber++;
                Row row = rowIterator.next();
                processed++;

                Optional<BulkRow> parsed = parseBulkRow(row, header, rowNumber);
                if (parsed.isEmpty()) {
                    failed++;
                    continue;
                }

                batch.add(parsed.get());
                if (batch.size() >= BULK_BATCH_SIZE) {
                    BulkResult result = executeBatchTransactional(batch, upsert);
                    created += result.created();
                    updated += result.updated();
                    failed += result.failed();
                    batch.clear();
                }
            }

            if (!batch.isEmpty()) {
                BulkResult result = executeBatchTransactional(batch, upsert);
                created += result.created();
                updated += result.updated();
                failed += result.failed();
            }

            return new BulkImportResponse(processed, created, updated, failed);
        } catch (BadRequestException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new BadRequestException("Failed to process excel file: " + ex.getMessage());
        }
    }

    private BulkResult executeBatchTransactional(List<BulkRow> rows, boolean upsert) {
        BulkResult result = transactionTemplate.execute(status -> flushBulkBatch(rows, upsert));
        if (result == null) {
            throw new BadRequestException("Bulk batch processing failed unexpectedly");
        }
        return result;
    }

    private Map<String, Integer> buildHeaderIndex(Row headerRow) {
        Map<String, Integer> index = new HashMap<>();
        for (Cell cell : headerRow) {
            String key = normalizeKey(readCellAsString(cell));
            if (!key.isBlank()) {
                index.put(key, cell.getColumnIndex());
            }
        }

        if (!index.containsKey("name") || !index.containsKey("dateofbirth") || !index.containsKey("nicnumber")) {
            throw new BadRequestException("Excel header must include Name, DateOfBirth, and NICNumber");
        }
        return index;
    }

    private Optional<BulkRow> parseBulkRow(Row row, Map<String, Integer> header, int rowNumber) {
        String name = readColumn(row, header, "name");
        String nic = readColumn(row, header, "nicnumber");
        LocalDate dob = readDateColumn(row, header, "dateofbirth");

        if (name.isBlank() || nic.isBlank() || dob == null) {
            return Optional.empty();
        }

        return Optional.of(new BulkRow(clean(name), dob, clean(nic), rowNumber));
    }

    private BulkResult flushBulkBatch(List<BulkRow> rows, boolean upsert) {
        LinkedHashMap<String, BulkRow> uniqueByNic = new LinkedHashMap<>();
        long duplicateRows = 0;

        for (BulkRow row : rows) {
            String key = normalizeKey(row.nicNumber());
            if (uniqueByNic.containsKey(key)) {
                duplicateRows++;
                continue;
            }
            uniqueByNic.put(key, row);
        }

        List<BulkRow> uniqueRows = new ArrayList<>(uniqueByNic.values());
        Map<String, Long> existingIdsByNic = fetchExistingIdsByNic(uniqueRows.stream().map(BulkRow::nicNumber).toList());

        List<BulkRow> toInsert = new ArrayList<>();
        List<BulkRow> toUpdate = new ArrayList<>();

        for (BulkRow row : uniqueRows) {
            Long existingId = existingIdsByNic.get(normalizeKey(row.nicNumber()));
            if (existingId == null) {
                toInsert.add(row);
            } else if (upsert) {
                toUpdate.add(row.withId(existingId));
            }
        }

        if (!toInsert.isEmpty()) {
            jdbcTemplate.batchUpdate(
                    "insert into customers(name, date_of_birth, nic_number) values (?, ?, ?)",
                    toInsert,
                    1000,
                    (PreparedStatement ps, BulkRow row) -> {
                        ps.setString(1, row.name());
                        ps.setDate(2, Date.valueOf(row.dateOfBirth()));
                        ps.setString(3, row.nicNumber());
                    }
            );
        }

        if (!toUpdate.isEmpty()) {
            jdbcTemplate.batchUpdate(
                    "update customers set name = ?, date_of_birth = ? where id = ?",
                    toUpdate,
                    1000,
                    (PreparedStatement ps, BulkRow row) -> {
                        ps.setString(1, row.name());
                        ps.setDate(2, Date.valueOf(row.dateOfBirth()));
                        ps.setObject(3, row.id(), Types.BIGINT);
                    }
            );
        }

        long failed = duplicateRows + (!upsert ? (uniqueRows.size() - toInsert.size()) : 0);
        return new BulkResult(toInsert.size(), toUpdate.size(), failed);
    }

    private Map<String, Long> fetchExistingIdsByNic(List<String> nicNumbers) {
        if (nicNumbers.isEmpty()) {
            return Map.of();
        }

        Map<String, Long> result = new HashMap<>();
        int chunkSize = 1000;
        for (int i = 0; i < nicNumbers.size(); i += chunkSize) {
            List<String> chunk = nicNumbers.subList(i, Math.min(i + chunkSize, nicNumbers.size()));
            List<Customer> existing = customerRepository.findByNicNumberIn(chunk);
            for (Customer customer : existing) {
                result.put(normalizeKey(customer.getNicNumber()), customer.getId());
            }
        }
        return result;
    }

    private String readColumn(Row row, Map<String, Integer> header, String column) {
        Integer index = header.get(column);
        if (index == null) {
            return "";
        }
        Cell cell = row.getCell(index);
        if (cell == null) {
            return "";
        }
        return clean(readCellAsString(cell));
    }

    private LocalDate readDateColumn(Row row, Map<String, Integer> header, String column) {
        Integer index = header.get(column);
        if (index == null) {
            return null;
        }
        Cell cell = row.getCell(index);
        if (cell == null) {
            return null;
        }

        if (cell.getCellType() == CellType.NUMERIC && DateUtil.isCellDateFormatted(cell)) {
            return cell.getLocalDateTimeCellValue().toLocalDate();
        }

        String raw = clean(readCellAsString(cell));
        if (raw.isBlank()) {
            return null;
        }

        List<DateTimeFormatter> formatters = List.of(
                DateTimeFormatter.ISO_LOCAL_DATE,
                DateTimeFormatter.ofPattern("d/M/uuuu"),
                DateTimeFormatter.ofPattern("d-M-uuuu")
        );

        for (DateTimeFormatter formatter : formatters) {
            try {
                return LocalDate.parse(raw, formatter);
            } catch (DateTimeParseException ignored) {
            }
        }
        return null;
    }

    private String readCellAsString(Cell cell) {
        if (cell == null) {
            return "";
        }

        if (cell.getCellType() == CellType.STRING) {
            return cell.getStringCellValue();
        }
        if (cell.getCellType() == CellType.NUMERIC) {
            if (DateUtil.isCellDateFormatted(cell)) {
                return cell.getLocalDateTimeCellValue().toLocalDate().toString();
            }
            double numeric = cell.getNumericCellValue();
            long asLong = (long) numeric;
            if (Math.abs(numeric - asLong) < 0.0000001d) {
                return String.valueOf(asLong);
            }
            return String.valueOf(numeric);
        }
        if (cell.getCellType() == CellType.BOOLEAN) {
            return String.valueOf(cell.getBooleanCellValue());
        }
        if (cell.getCellType() == CellType.FORMULA) {
            return cell.getCellFormula();
        }
        return "";
    }

    private CustomerResponse toResponse(Customer customer) {
        List<String> mobileNumbers = customer.getMobileNumbers().stream()
                .map(CustomerMobileNumber::getMobileNumber)
                .sorted()
                .toList();

        List<AddressResponse> addresses = customer.getAddresses().stream()
                .sorted(Comparator.comparing(CustomerAddress::getId, Comparator.nullsLast(Comparator.naturalOrder())))
                .map(a -> new AddressResponse(
                        a.getId(),
                        a.getAddressLine1(),
                        a.getAddressLine2(),
                        a.getCity().getName(),
                        a.getCountry().getName()
                ))
                .toList();

        List<FamilyMemberResponse> familyMembers = customer.getFamilyMembers().stream()
                .sorted(Comparator.comparing(Customer::getId))
                .map(member -> new FamilyMemberResponse(member.getId(), member.getName(), member.getNicNumber()))
                .toList();

        return new CustomerResponse(
                customer.getId(),
                customer.getName(),
                customer.getDateOfBirth(),
                customer.getNicNumber(),
                mobileNumbers,
                addresses,
                familyMembers
        );
    }

    private String clean(String value) {
        return value == null ? "" : value.trim();
    }

    private String normalizeKey(String value) {
        return clean(value).toLowerCase(Locale.ROOT);
    }

    private record BulkRow(String name, LocalDate dateOfBirth, String nicNumber, int rowNumber, Long id) {
        private BulkRow(String name, LocalDate dateOfBirth, String nicNumber, int rowNumber) {
            this(name, dateOfBirth, nicNumber, rowNumber, null);
        }

        private BulkRow withId(Long id) {
            return new BulkRow(name, dateOfBirth, nicNumber, rowNumber, id);
        }
    }

    private record BulkResult(long created, long updated, long failed) {
    }
}
