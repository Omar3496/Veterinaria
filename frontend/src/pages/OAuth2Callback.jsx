import { useEffect } from 'react'
import { useNavigate } from 'react-router-dom'
import api from '../api/axiosConfig'
import { useAuthStore } from '../store/authStore'

export default function OAuth2Callback() {
  const navigate = useNavigate()

  useEffect(() => {
    const hash = window.location.hash.replace(/^#/, '')
    const params = new URLSearchParams(hash)
    const token = params.get('token')

    window.history.replaceState(null, '', window.location.pathname)

    if (!token) {
      navigate('/login?oauth_error=' + encodeURIComponent('No se recibió token de autenticación'), { replace: true })
      return
    }

    useAuthStore.getState().login(token)
    const role = useAuthStore.getState().role

    if (role === 'Cliente') {
      api.get('/api/clientes/me')
        .then(() => {
          navigate('/portal', { replace: true })
        })
        .catch((err) => {
          if (err.response?.status === 404) {
            navigate('/completar-perfil', { replace: true })
          } else {
            useAuthStore.getState().logout()
            navigate('/login?oauth_error=' + encodeURIComponent('Error al verificar el perfil del cliente'), { replace: true })
          }
        })
    } else if (role) {
      navigate('/dashboard', { replace: true })
    } else {
      useAuthStore.getState().logout()
      navigate('/login?oauth_error=' + encodeURIComponent('Token de autenticación inválido'), { replace: true })
    }
  }, [navigate])

  return (
    <div className="min-h-screen flex items-center justify-center bg-slate-50">
      <div className="text-center space-y-3">
        <div className="animate-spin rounded-full h-8 w-8 border-2 border-[#047857] border-b-transparent mx-auto"></div>
        <p className="text-sm font-medium text-slate-600">Completando inicio de sesión...</p>
      </div>
    </div>
  )
}
