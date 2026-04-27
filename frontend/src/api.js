import axios from "axios";

const api = axios.create({
    baseURL: "http://localhost:8080/api",
    timeout: 1800000
});

export const fetchCustomers = (page, size, search) =>
    api.get("/customers", { params: { page, size, search: search || undefined } });

export const fetchCustomerById = (id) => api.get(`/customers/${id}`);

export const createCustomer = (payload) => api.post("/customers", payload);

export const updateCustomer = (id, payload) => api.put(`/customers/${id}`, payload);

export const bulkCreate = (file) => {
    const data = new FormData();
    data.append("file", file);
    return api.post("/customers/bulk/create", data, {
        headers: { "Content-Type": "multipart/form-data" }
    });
};

export const bulkUpsert = (file) => {
    const data = new FormData();
    data.append("file", file);
    return api.post("/customers/bulk/upsert", data, {
        headers: { "Content-Type": "multipart/form-data" }
    });
};
