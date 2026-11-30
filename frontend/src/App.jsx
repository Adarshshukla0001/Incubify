import { BrowserRouter, Routes, Route } from "react-router-dom";
import Home from "./pages/Home";
import Login from "./pages/Login";
import Register from "./pages/Register";
import Dashboard from "./pages/Dashboard";
import ClientProfile from "./pages/ClientProfile";
import ClientRequests from "./pages/ClientRequests";
import ClientApproved from "./pages/ClientApproved";
import ClientBookings from "./pages/ClientBookings";
import ClientPayment from "./pages/ClientPayment";
import ClientTerms from "./pages/ClientTerms";
import ClientSearch from "./pages/ClientSearch";
import ClientCompare from "./pages/ClientCompare";
import ClientPlanner from "./pages/ClientPlanner";
import PartnerRegister from "./pages/PartnerRegister";
import PartnerLogin from "./pages/PartnerLogin";
import PartnerDashboard from "./pages/PartnerDashboard";
import PartnerRequests from "./pages/PartnerRequests";
import PartnerCenters from "./pages/PartnerCenters";
import PartnerBookings from "./pages/PartnerBookings";
import PartnerProfile from "./pages/PartnerProfile";
import AdminLogin from "./pages/AdminLogin";
import AdminDashboard from "./pages/AdminDashboard";
import AdminCenters from "./pages/AdminCenters";
import AdminUsers from "./pages/AdminUsers";
import AdminPartners from "./pages/AdminPartners";
import AdminApprovals from "./pages/AdminApprovals";
import AdminBookings from "./pages/AdminBookings";
import Profile from "./pages/Profile";

function App() {
  return (
    <BrowserRouter>
      <Routes>
        <Route path="/" element={<Home />} />
        <Route path="/login" element={<Login />} />
        <Route path="/register" element={<Register />} />
        <Route path="/dashboard" element={<Dashboard />} />
        <Route path="/client/profile" element={<Profile />} />
        <Route path="/client/requests" element={<ClientRequests />} />
        <Route path="/client/approved" element={<ClientApproved />} />
        <Route path="/client/bookings" element={<ClientBookings />} />
        <Route path="/client/payment" element={<ClientPayment />} />
        <Route path="/client/terms" element={<ClientTerms />} />
        <Route path="/client/search" element={<ClientSearch />} />
        <Route path="/client/compare" element={<ClientCompare />} />
        <Route path="/client/planner" element={<ClientPlanner />} />
        <Route path="/partner/register" element={<PartnerRegister />} />
        <Route path="/partner/login" element={<PartnerLogin />} />
        <Route path="/partner-dashboard" element={<PartnerDashboard />} />
        <Route path="/partner/requests" element={<PartnerRequests />} />
        <Route path="/partner/centers" element={<PartnerCenters />} />
        <Route path="/partner/bookings" element={<PartnerBookings />} />
        <Route path="/partner/profile" element={<Profile />} />

        <Route path="/admin/login" element={<AdminLogin />} />
        <Route path="/admin/dashboard" element={<AdminDashboard />} />
        <Route path="/admin/users" element={<AdminUsers />} />
        <Route path="/admin/partners" element={<AdminPartners />} />
        <Route path="/admin/centers" element={<AdminCenters />} />
        <Route path="/admin/approvals" element={<AdminApprovals />} />
        <Route path="/admin/bookings" element={<AdminBookings />} />
        <Route path="/admin/profile" element={<Profile />} />
      </Routes>
    </BrowserRouter>
  );
}

export default App;

