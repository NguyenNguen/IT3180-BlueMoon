import axios from 'axios';

/**
 * Pre-configured Axios HTTP client instance for communicating with the BlueMoon Spring Boot REST API.
 * Sets the base URL and default JSON headers for all outgoing requests.
 */
const axiosClient = axios.create({
    baseURL: 'http://localhost:8080/api',
    headers: {
        'Content-Type': 'application/json',
    },
});

/**
 * Request interceptor that automatically attaches the JWT Bearer token
 * from localStorage to the Authorization header of every outgoing request.
 */
axiosClient.interceptors.request.use((config) => {
    const token = localStorage.getItem('token');
    if (token) {
        config.headers.Authorization = `Bearer ${token}`;
    }
    return config;
});

export default axiosClient;