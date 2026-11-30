import { useEffect } from "react";
import { useNavigate } from "react-router-dom";

export default function ClientProfile() {
  const navigate = useNavigate();
  useEffect(() => {
    navigate("/client/profile");
  }, [navigate]);
  return null;
}
