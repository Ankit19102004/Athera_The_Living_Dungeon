// The router: hero creation is open to everyone; every other screen needs a chosen hero.
import { Navigate, Route, Routes } from "react-router-dom";
import RequireHero from "./components/RequireHero";
import StageBackground from "./components/StageBackground";
import Battle from "./screens/Battle";
import Character from "./screens/Character";
import City from "./screens/City";
import Guild from "./screens/Guild";
import HeroCreate from "./screens/HeroCreate";
import Inventory from "./screens/Inventory";
import Store from "./screens/Store";

export default function App() {
  return (
    <>
      <StageBackground />
      <Routes>
        <Route path="/create" element={<HeroCreate />} />
        <Route element={<RequireHero />}>
          <Route path="/" element={<City />} />
          <Route path="/battle" element={<Battle />} />
          <Route path="/character" element={<Character />} />
          <Route path="/guild" element={<Guild />} />
          <Route path="/store" element={<Store />} />
          <Route path="/inventory" element={<Inventory />} />
        </Route>
        <Route path="*" element={<Navigate to="/" replace />} />
      </Routes>
    </>
  );
}
