import React, { useEffect, useMemo, useState } from "react";
import {
    bulkCreate,
    bulkUpsert,
    createCustomer,
    fetchCustomerById,
    fetchCustomers,
    updateCustomer
} from "./api";

const createEmptyAddress = () => ({
    addressLine1: "",
    addressLine2: "",
    city: "",
    country: ""
});

const createEmptyForm = () => ({
    id: null,
    name: "",
    dateOfBirth: "",
    nicNumber: "",
    mobileNumbersText: "",
    addresses: [createEmptyAddress()],
    familyMemberIds: []
});

function App() {
    const [customers, setCustomers] = useState([]);
    const [selectedCustomer, setSelectedCustomer] = useState(null);
    const [form, setForm] = useState(createEmptyForm);
    const [page, setPage] = useState(0);
    const [size] = useState(10);
    const [totalPages, setTotalPages] = useState(0);
    const [search, setSearch] = useState("");
    const [message, setMessage] = useState("");
    const [bulkFile, setBulkFile] = useState(null);

    useEffect(() => {
        loadCustomers();
    }, [page]);

    const familyOptions = useMemo(() => customers.filter((c) => c.id !== form.id), [customers, form.id]);

    const loadCustomers = async (searchText, pageOverride = page) => {
        try {
            const response = await fetchCustomers(pageOverride, size, searchText ?? search);
            setCustomers(response.data.content || []);
            setTotalPages(response.data.totalPages || 0);
        } catch (err) {
            setMessage(err.response?.data?.message || "Failed to load customers");
        }
    };

    const loadCustomerDetail = async (id) => {
        try {
            const response = await fetchCustomerById(id);
            setSelectedCustomer(response.data);
            setMessage("");
        } catch (err) {
            setMessage(err.response?.data?.message || "Failed to load customer");
        }
    };

    const resetForm = () => {
        setForm(createEmptyForm());
    };

    const onEdit = async (id) => {
        try {
            const response = await fetchCustomerById(id);
            const customer = response.data;
            const formAddresses = customer.addresses?.length
                ? customer.addresses.map((address) => ({
                    addressLine1: address.addressLine1 || "",
                    addressLine2: address.addressLine2 || "",
                    city: address.city || "",
                    country: address.country || ""
                }))
                : [createEmptyAddress()];

            setForm({
                id: customer.id,
                name: customer.name,
                dateOfBirth: customer.dateOfBirth,
                nicNumber: customer.nicNumber,
                mobileNumbersText: (customer.mobileNumbers || []).join(","),
                addresses: formAddresses,
                familyMemberIds: (customer.familyMembers || []).map((f) => f.id)
            });
            setSelectedCustomer(customer);
            setMessage("Editing customer " + customer.nicNumber);
        } catch (err) {
            setMessage(err.response?.data?.message || "Failed to load customer for edit");
        }
    };

    const handleAddressChange = (index, field, value) => {
        setForm((prev) => ({
            ...prev,
            addresses: prev.addresses.map((address, idx) =>
                idx === index ? { ...address, [field]: value } : address
            )
        }));
    };

    const addAddressRow = () => {
        setForm((prev) => ({ ...prev, addresses: [...prev.addresses, createEmptyAddress()] }));
    };

    const removeAddressRow = (index) => {
        setForm((prev) => {
            if (prev.addresses.length === 1) {
                return { ...prev, addresses: [createEmptyAddress()] };
            }
            return {
                ...prev,
                addresses: prev.addresses.filter((_, idx) => idx !== index)
            };
        });
    };

    const submitCustomer = async (event) => {
        event.preventDefault();

        const nonEmptyAddresses = form.addresses.filter((address) =>
            [address.addressLine1, address.addressLine2, address.city, address.country].some(
                (value) => value && value.trim()
            )
        );

        const hasIncompleteAddress = nonEmptyAddresses.some(
            (address) => !address.addressLine1.trim() || !address.city.trim() || !address.country.trim()
        );

        if (hasIncompleteAddress) {
            setMessage("Each address must include Address Line 1, City, and Country, or be left blank.");
            return;
        }

        const payload = {
            name: form.name,
            dateOfBirth: form.dateOfBirth,
            nicNumber: form.nicNumber,
            mobileNumbers: form.mobileNumbersText
                ? form.mobileNumbersText
                    .split(",")
                    .map((m) => m.trim())
                    .filter(Boolean)
                : [],
            addresses: nonEmptyAddresses.map((address) => ({
                addressLine1: address.addressLine1.trim(),
                addressLine2: address.addressLine2.trim(),
                city: address.city.trim(),
                country: address.country.trim()
            })),
            familyMemberIds: form.familyMemberIds
        };

        try {
            let saved;
            if (form.id) {
                saved = await updateCustomer(form.id, payload);
                setMessage("Customer updated successfully");
            } else {
                saved = await createCustomer(payload);
                setMessage("Customer created successfully");
            }
            resetForm();
            await loadCustomers();
            if (saved?.data?.id) {
                await loadCustomerDetail(saved.data.id);
            }
        } catch (err) {
            setMessage(err.response?.data?.message || "Save failed");
        }
    };

    const handleFamilyChange = (event) => {
        const values = Array.from(event.target.selectedOptions).map((opt) => Number(opt.value));
        setForm((prev) => ({ ...prev, familyMemberIds: values }));
    };

    const submitBulk = async (upsertMode) => {
        if (!bulkFile) {
            setMessage("Please select an Excel file first");
            return;
        }

        try {
            const response = upsertMode ? await bulkUpsert(bulkFile) : await bulkCreate(bulkFile);
            const result = response.data;
            setMessage(
                `Processed: ${result.processed}, Created: ${result.created}, Updated: ${result.updated}, Failed: ${result.failed}`
            );
            await loadCustomers();
        } catch (err) {
            setMessage(err.response?.data?.message || "Bulk import failed");
        }
    };

    const onSearch = async (event) => {
        event.preventDefault();
        setPage(0);
        await loadCustomers(search, 0);
    };

    return (
        <div className="app-shell">
            <header className="hero">
                <h1>Customer Management Studio</h1>
                <p>Create, update, and bulk import customers with high-volume Excel support.</p>
            </header>

            {message ? <div className="message">{message}</div> : null}

            <section className="panel">
                <h2>{form.id ? "Update Customer" : "Create Customer"}</h2>
                <form className="grid-form" onSubmit={submitCustomer}>
                    <input
                        required
                        placeholder="Name"
                        value={form.name}
                        onChange={(e) => setForm((prev) => ({ ...prev, name: e.target.value }))}
                    />
                    <input
                        type="date"
                        required
                        value={form.dateOfBirth}
                        onChange={(e) => setForm((prev) => ({ ...prev, dateOfBirth: e.target.value }))}
                    />
                    <input
                        required
                        placeholder="NIC Number"
                        value={form.nicNumber}
                        onChange={(e) => setForm((prev) => ({ ...prev, nicNumber: e.target.value }))}
                    />
                    <input
                        placeholder="Mobile numbers (comma-separated)"
                        value={form.mobileNumbersText}
                        onChange={(e) => setForm((prev) => ({ ...prev, mobileNumbersText: e.target.value }))}
                    />

                    <div className="addresses-section">
                        <div className="addresses-header">
                            <h3>Addresses (Optional)</h3>
                            <button type="button" onClick={addAddressRow} className="ghost small">
                                Add Address
                            </button>
                        </div>

                        {form.addresses.map((address, index) => (
                            <div className="address-card" key={`address-${index}`}>
                                <div className="address-card-header">
                                    <strong>Address {index + 1}</strong>
                                    <button
                                        type="button"
                                        onClick={() => removeAddressRow(index)}
                                        className="ghost small"
                                    >
                                        Remove
                                    </button>
                                </div>
                                <div className="address-grid">
                                    <input
                                        placeholder="Address Line 1"
                                        value={address.addressLine1}
                                        onChange={(e) => handleAddressChange(index, "addressLine1", e.target.value)}
                                    />
                                    <input
                                        placeholder="Address Line 2"
                                        value={address.addressLine2}
                                        onChange={(e) => handleAddressChange(index, "addressLine2", e.target.value)}
                                    />
                                    <input
                                        placeholder="City"
                                        value={address.city}
                                        onChange={(e) => handleAddressChange(index, "city", e.target.value)}
                                    />
                                    <input
                                        placeholder="Country"
                                        value={address.country}
                                        onChange={(e) => handleAddressChange(index, "country", e.target.value)}
                                    />
                                </div>
                            </div>
                        ))}
                    </div>

                    <select multiple value={form.familyMemberIds} onChange={handleFamilyChange}>
                        {familyOptions.map((option) => (
                            <option key={option.id} value={option.id}>
                                {option.name} ({option.nicNumber})
                            </option>
                        ))}
                    </select>

                    <div className="button-row">
                        <button type="submit">{form.id ? "Update" : "Create"}</button>
                        <button type="button" onClick={resetForm} className="ghost">
                            Reset
                        </button>
                    </div>
                </form>
            </section>

            <section className="panel">
                <h2>Bulk Import (Excel .xlsx)</h2>
                <div className="bulk-row">
                    <input type="file" accept=".xlsx" onChange={(e) => setBulkFile(e.target.files?.[0])} />
                    <button onClick={() => submitBulk(false)}>Bulk Create</button>
                    <button onClick={() => submitBulk(true)} className="ghost">
                        Bulk Upsert
                    </button>
                </div>
            </section>

            <section className="panel">
                <h2>Customers</h2>
                <form className="search-row" onSubmit={onSearch}>
                    <input
                        placeholder="Search by name or NIC"
                        value={search}
                        onChange={(e) => setSearch(e.target.value)}
                    />
                    <button type="submit">Search</button>
                </form>

                <div className="table-wrap">
                    <table>
                        <thead>
                            <tr>
                                <th>ID</th>
                                <th>Name</th>
                                <th>DOB</th>
                                <th>NIC</th>
                                <th>Actions</th>
                            </tr>
                        </thead>
                        <tbody>
                            {customers.map((customer) => (
                                <tr key={customer.id}>
                                    <td>{customer.id}</td>
                                    <td>{customer.name}</td>
                                    <td>{customer.dateOfBirth}</td>
                                    <td>{customer.nicNumber}</td>
                                    <td>
                                        <button onClick={() => loadCustomerDetail(customer.id)}>View</button>
                                        <button onClick={() => onEdit(customer.id)} className="ghost small">
                                            Edit
                                        </button>
                                    </td>
                                </tr>
                            ))}
                        </tbody>
                    </table>
                </div>

                <div className="pager">
                    <button disabled={page === 0} onClick={() => setPage((p) => p - 1)}>
                        Prev
                    </button>
                    <span>
                        Page {page + 1} of {Math.max(totalPages, 1)}
                    </span>
                    <button disabled={page + 1 >= totalPages} onClick={() => setPage((p) => p + 1)}>
                        Next
                    </button>
                </div>
            </section>

            {selectedCustomer ? (
                <section className="panel">
                    <h2>Customer Details</h2>

                    <div className="details-grid">
                        <div className="details-block">
                            <h3>Basic</h3>
                            <p><strong>ID:</strong> {selectedCustomer.id}</p>
                            <p><strong>Name:</strong> {selectedCustomer.name}</p>
                            <p><strong>DOB:</strong> {selectedCustomer.dateOfBirth}</p>
                            <p><strong>NIC:</strong> {selectedCustomer.nicNumber}</p>
                        </div>

                        <div className="details-block">
                            <h3>Mobile Numbers</h3>
                            {selectedCustomer.mobileNumbers?.length ? (
                                <ul>
                                    {selectedCustomer.mobileNumbers.map((number) => (
                                        <li key={number}>{number}</li>
                                    ))}
                                </ul>
                            ) : (
                                <p>No mobile numbers</p>
                            )}
                        </div>

                        <div className="details-block">
                            <h3>Family Members</h3>
                            {selectedCustomer.familyMembers?.length ? (
                                <ul>
                                    {selectedCustomer.familyMembers.map((member) => (
                                        <li key={member.id}>
                                            {member.name} ({member.nicNumber})
                                        </li>
                                    ))}
                                </ul>
                            ) : (
                                <p>No family members</p>
                            )}
                        </div>
                    </div>

                    <div className="details-block address-list-block">
                        <h3>Addresses</h3>
                        {selectedCustomer.addresses?.length ? (
                            <div className="address-list">
                                {selectedCustomer.addresses.map((address) => (
                                    <div className="address-card" key={address.id}>
                                        <p><strong>Line 1:</strong> {address.addressLine1}</p>
                                        <p><strong>Line 2:</strong> {address.addressLine2 || "-"}</p>
                                        <p><strong>City:</strong> {address.city}</p>
                                        <p><strong>Country:</strong> {address.country}</p>
                                    </div>
                                ))}
                            </div>
                        ) : (
                            <p>No addresses</p>
                        )}
                    </div>
                </section>
            ) : null}

        </div>
    );
}

export default App;
