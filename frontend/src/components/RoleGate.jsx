import React from 'react';
import { Navigate } from 'react-router-dom';
import { useAuthStore } from '../store/authStore';

export const getHomeRouteForRole = (role) => (role === 'Cliente' ? '/portal' : '/dashboard');

export const RoleGate = ({ allowedRoles, redirect = false, children }) => {
  const role = useAuthStore((state) => state.role);

  if (!role) {
    return redirect ? <Navigate to="/login" replace /> : null;
  }

  if (!allowedRoles.includes(role)) {
    return redirect ? <Navigate to={getHomeRouteForRole(role)} replace /> : null;
  }

  return <>{children}</>;
};
