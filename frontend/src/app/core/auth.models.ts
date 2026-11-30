export interface PermissionGrant { code: string; scope: string; }

export interface AuthProfile {
  id: string;
  username: string;
  fullName: string;
  employeeId: string | null;
  roles: string[];
  permissions: PermissionGrant[];
  mustChangePassword: boolean;
  sessionId: number;
  recentlyAuthenticated: boolean;
  createdAt: string;
  lastActivityAt: string;
  idleExpiresAt: string;
  absoluteExpiresAt: string;
}

export interface ApiError {
  errorCode?: string;
  detail?: string;
  status?: number;
}
