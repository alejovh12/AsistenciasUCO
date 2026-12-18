"""Pruebas offline (stdlib) de `prune-resources`, de la elección de contraseñas de `verify-decisions` (TD-073) y del
emparejamiento de cuentas de `dataset-users`.

Uso: python -X utf8 -I -m unittest discover -s infra/security-baseline/scripts -p "test_*.py"
No llaman a Keycloak ni al PDP ni leen lab.env.
"""
import os
import sys
import tempfile
import unittest

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
os.environ.setdefault("USERPROFILE", tempfile.gettempdir())  # lab_pdp calcula rutas al importarse; no lee archivos
import provision_asistencias as P  # noqa: E402


class SeleccionDeRecursosHuerfanosTest(unittest.TestCase):

    def test_solo_borra_recursos_fuera_del_catalogo_y_sin_concesiones(self):
        catalogo = {("GET", "/a"), ("POST", "/b")}
        recursos = {("GET", "/a"): "1", ("POST", "/b"): "2", ("GET", "/vieja"): "3", ("PUT", "/retirada"): "4"}
        concesiones = {"DOCENTE": {("GET", "/a")}, "ESTUDIANTE": {("PUT", "/retirada")}}
        self.assertEqual([("GET", "/vieja", "3")], P.select_prunable_resources(catalogo, recursos, concesiones))

    def test_sin_roles_ni_huerfanos_no_hay_candidatos(self):
        self.assertEqual([], P.select_prunable_resources({("GET", "/a")}, {("GET", "/a"): "1"}, {}))

    def test_devuelve_orden_estable(self):
        recursos = {("POST", "/z"): "1", ("GET", "/y"): "2"}
        self.assertEqual([("GET", "/y", "2"), ("POST", "/z", "1")], P.select_prunable_resources(set(), recursos, {}))


class ContrasenasDeVerifyDecisionsTest(unittest.TestCase):

    def test_prueba_primero_la_comun_y_luego_la_de_lab_env(self):
        env = {"LAB_USER_UCO_DECANO_PASSWORD": "vieja"}
        self.assertEqual(["comun", "vieja"],
                         P.password_candidates(env, "uco-decano", {P.DATASET_PASSWORD_ENV: "comun"}))

    def test_sin_variable_usa_solo_lab_env(self):
        self.assertEqual(["vieja"], P.password_candidates({"LAB_USER_UCO_DOCENTE_PASSWORD": "vieja"}, "uco-docente", {}))

    def test_no_repite_contrasenas_iguales(self):
        env = {"LAB_USER_UCO_DOCENTE_PASSWORD": "igual"}
        self.assertEqual(["igual"], P.password_candidates(env, "uco-docente", {P.DATASET_PASSWORD_ENV: "igual"}))

    def test_sin_ninguna_devuelve_vacio(self):
        self.assertEqual([], P.password_candidates({}, "uco-docente", {}))


class CuentaDelConjuntoTest(unittest.TestCase):
    """Emparejamiento de un usuario del conjunto de datos con su cuenta de Keycloak (por idUsuario, correo y usuario)."""

    MARIANA = {"username": "1036100266", "email": "mariana.echeverri@uco.edu.co", "idUsuario": "07EE46D8-AAAA"}

    @staticmethod
    def _cuenta(username, email, id_usuario=None):
        cuenta = {"username": username, "email": email}
        if id_usuario:
            cuenta["attributes"] = {P.USER_ID_ATTRIBUTE: [id_usuario]}
        return cuenta

    def test_cuenta_vieja_con_la_misma_cedula_no_desplaza_a_la_cuenta_real(self):
        vieja = self._cuenta("1036100266", "decana.ce.pruebafinal@uco.edu.co", "c92dafb0-bbbb")
        real = self._cuenta("mariana.echeverri", "mariana.echeverri@uco.edu.co", "07ee46d8-aaaa")
        self.assertIs(real, P.cuenta_del_conjunto(self.MARIANA, [vieja, real]))

    def test_sin_id_usuario_empareja_por_correo_antes_que_por_usuario(self):
        vieja = self._cuenta("1036100266", "otra@uco.edu.co")
        real = self._cuenta("mariana.echeverri", "Mariana.Echeverri@uco.edu.co")
        self.assertIs(real, P.cuenta_del_conjunto(self.MARIANA, [vieja, real]))

    def test_id_usuario_gana_aunque_el_correo_haya_cambiado(self):
        propia = self._cuenta("1036100266", "correo.anterior@uco.edu.co", "07ee46d8-aaaa")
        self.assertIs(propia, P.cuenta_del_conjunto(self.MARIANA, [propia]))

    def test_solo_coincide_el_usuario(self):
        cuenta = self._cuenta("1036100266", None)
        self.assertIs(cuenta, P.cuenta_del_conjunto(self.MARIANA, [cuenta]))

    def test_sin_coincidencias_hay_que_crearla(self):
        self.assertIsNone(P.cuenta_del_conjunto(self.MARIANA, [self._cuenta("otro", "otro@uco.edu.co", "zzz")]))


if __name__ == "__main__":
    unittest.main()
