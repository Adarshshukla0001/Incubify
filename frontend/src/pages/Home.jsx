import { useEffect, useState, useRef } from "react";
import { Link } from "react-router-dom";
import {
  ArrowRight,
  Building2,
  CheckCircle2,
  MapPin,
  Rocket,
  Search,
  Shield,
  Sparkles,
  Star,
  Users,
  Wifi,
  X,
  Zap,
  ChevronDown,
} from "lucide-react";
import logo from "../assets/logo.png";
import api from "../services/api";

const defaultCenters = [
  {
    name: "TechNest Innovation Hub",
    location: "Bangalore, India",
    price: "₹25,000",
    rating: 4.8,
    image: "https://images.unsplash.com/photo-1497366216548-37526070297c?w=800&auto=format&fit=crop&q=60",
    tags: ["WiFi", "Mentorship", "24/7 Access"],
  },
  {
    name: "GreenTech Incubation Center",
    location: "Pune, India",
    price: "₹18,500",
    rating: 4.6,
    image: "https://images.unsplash.com/photo-1497366811353-6870744d04b2?w=800&auto=format&fit=crop&q=60",
    tags: ["Labs", "Funding", "Networking"],
  },
  {
    name: "Startup Arena Mumbai",
    location: "Mumbai, India",
    price: "₹35,000",
    rating: 4.9,
    image: "https://images.unsplash.com/photo-1504384308090-c894fdcc538d?w=800&auto=format&fit=crop&q=60",
    tags: ["Premium", "Events", "Investor Access"],
  },
];

function Home() {
  const [menuOpen, setMenuOpen] = useState(false);
  const [centers, setCenters] = useState([]);
  const [centersLoading, setCentersLoading] = useState(true);
  const [authDropdownOpen, setAuthDropdownOpen] = useState(false);
  const dropdownRef = useRef(null);

  useEffect(() => {
    const loadCenters = async () => {
      try {
        setCentersLoading(true);
        const res = await api.get("/api/centers/approved");
        const data = res.data || [];
        console.log("Featured centers API response:", data);
        setCenters(data.slice(0, 3));
      } catch (err) {
        console.error("Failed to load featured centers:", err);
      } finally {
        setCentersLoading(false);
      }
    };

    loadCenters();
  }, []);

  const featuredCenters = centers.length > 0
    ? centers.map((c) => ({
        name: c.name || "Unnamed Center",
        location: c.address || "India",
        price: c.yearlyPrice ? `₹${Number(c.yearlyPrice).toLocaleString("en-IN")}` : (c.monthlyPrice ? `₹${Number(c.monthlyPrice).toLocaleString("en-IN")}/mo` : "Price on request"),
        rating: c.rating || 4.5,
        image: c.mainImage || c.centerImage || "https://images.unsplash.com/photo-1497366216548-37526070297c?w=800&auto=format&fit=crop&q=60",
        tags: [
          ...(c.internetWiFi ? ["WiFi"] : []),
          ...(c.meetingRooms ? ["Meeting Rooms"] : []),
          ...(c.labsInfrastructure ? ["Labs"] : []),
        ].slice(0, 3) || ["Premium"],
      }))
    : defaultCenters;

  return (
    <div className="min-h-screen bg-white text-slate-900">
      <header className="sticky top-0 z-50 border-b border-slate-200 bg-white/90 backdrop-blur-md">
        <nav className="mx-auto flex w-full max-w-7xl items-center justify-between px-4 py-4 sm:px-6 lg:px-8">
          <Link to="/" className="flex items-center gap-3">
            <img src={logo} alt="Incubify logo" className="h-11 w-11 object-contain" loading="lazy" />
            <div>
              <p className="text-lg font-extrabold tracking-tight text-slate-900">Incubify</p>
              <p className="text-[10px] font-semibold uppercase tracking-wider text-brand-600">Incubation Discovery Platform</p>
            </div>
          </Link>

          <div className="hidden items-center gap-8 text-sm font-semibold text-slate-600 md:flex">
            <a href="#featured" className="transition hover:text-brand-600">Centers</a>
            <a href="#features" className="transition hover:text-brand-600">Features</a>
            <a href="#how-it-works" className="transition hover:text-brand-600">How It Works</a>
            <a href="#testimonials" className="transition hover:text-brand-600">Testimonials</a>
          </div>

          <div className="flex items-center gap-2 sm:gap-3">
            <div className="relative" ref={dropdownRef}>
              <button
                onClick={() => setAuthDropdownOpen(!authDropdownOpen)}
                className="btn-primary px-3 py-2 sm:px-4 flex items-center gap-1"
              >
                Sign In <ChevronDown className="h-4 w-4" />
              </button>
              {authDropdownOpen ? (
                <div className="absolute right-0 mt-2 w-48 rounded-2xl bg-white shadow-xl border border-slate-200 py-2 z-50">
                  <Link to="/login" onClick={() => setAuthDropdownOpen(false)} className="block px-4 py-2 text-sm text-slate-700 hover:bg-slate-50">Login</Link>
                  <Link to="/partner/login" onClick={() => setAuthDropdownOpen(false)} className="block px-4 py-2 text-sm text-slate-700 hover:bg-slate-50">Partner Login</Link>
                  <Link to="/partner/register" onClick={() => setAuthDropdownOpen(false)} className="block px-4 py-2 text-sm text-slate-700 hover:bg-slate-50">Partner Sign Up</Link>
                  <div className="border-t border-slate-100 my-1" />
                  <Link to="/admin/login" onClick={() => setAuthDropdownOpen(false)} className="block px-4 py-2 text-sm text-slate-700 hover:bg-slate-50">Admin Login</Link>
                </div>
              ) : null}
            </div>
            <button className="md:hidden rounded-lg p-2 text-slate-600 hover:bg-slate-100" onClick={() => setMenuOpen(true)}>
              <svg className="h-5 w-5" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2} d="M4 6h16M4 12h16M4 18h16" /></svg>
            </button>
          </div>
        </nav>

        {menuOpen ? (
          <div className="fixed inset-0 z-50 bg-slate-950/50 backdrop-blur-sm md:hidden" onClick={() => setMenuOpen(false)}>
            <div className="absolute right-0 top-0 h-full w-72 bg-white shadow-2xl p-6" onClick={(e) => e.stopPropagation()}>
              <div className="flex items-center justify-between mb-8">
                <p className="text-lg font-extrabold text-slate-900">Menu</p>
                <button onClick={() => setMenuOpen(false)} className="rounded-full p-2 text-slate-500 hover:bg-slate-100"><X className="h-5 w-5" /></button>
              </div>
              <nav className="space-y-4 text-sm font-semibold text-slate-700">
                <a href="#featured" onClick={() => setMenuOpen(false)} className="block py-2">Centers</a>
                <a href="#features" onClick={() => setMenuOpen(false)} className="block py-2">Features</a>
                <a href="#how-it-works" onClick={() => setMenuOpen(false)} className="block py-2">How It Works</a>
                <a href="#testimonials" onClick={() => setMenuOpen(false)} className="block py-2">Testimonials</a>
                <div className="pt-4 border-t border-slate-100 space-y-2">
                  <Link to="/login" onClick={() => setMenuOpen(false)} className="block w-full text-center rounded-xl border border-slate-200 px-4 py-2.5">Login</Link>
                  <Link to="/register" onClick={() => setMenuOpen(false)} className="block w-full text-center rounded-xl bg-brand-600 px-4 py-2.5 text-white">Get Started</Link>
                  <Link to="/partner/login" onClick={() => setMenuOpen(false)} className="block w-full text-center rounded-xl border border-slate-200 px-4 py-2.5">Partner Login</Link>
                  <Link to="/partner/register" onClick={() => setMenuOpen(false)} className="block w-full text-center rounded-xl bg-partner-600 px-4 py-2.5 text-white">Partner Sign Up</Link>
                  <div className="pt-2 border-t border-slate-100">
                    <Link to="/admin/login" onClick={() => setMenuOpen(false)} className="block w-full text-center rounded-xl border border-slate-200 px-4 py-2.5 text-slate-500">Admin Login</Link>
                  </div>
                </div>
              </nav>
            </div>
          </div>
        ) : null}
      </header>

      <main>
        {/* Hero Section */}
        <section className="relative overflow-hidden bg-gradient-to-br from-slate-900 via-slate-800 to-brand-900">
          <div className="absolute inset-0">
            <img
              src="https://images.unsplash.com/photo-1497366216548-37526070297c?w=1600&auto=format&fit=crop&q=80"
              alt="Modern incubation center workspace"
              className="h-full w-full object-cover opacity-20"
              loading="eager"
            />
            <div className="absolute inset-0 bg-gradient-to-r from-slate-900/90 via-slate-900/80 to-slate-900/80"></div>
          </div>

          <div className="relative mx-auto max-w-4xl px-4 py-24 sm:px-6 lg:px-8 text-center">
            <div className="animate-fade-in">
              <span className="inline-flex items-center gap-2 rounded-full border border-brand-400/30 bg-brand-500/10 px-4 py-1.5 text-xs font-bold uppercase tracking-wider text-brand-300">
                <Sparkles className="h-3.5 w-3.5" />
                #1 Incubation Platform
              </span>
              <h1 className="mt-8 text-4xl font-extrabold leading-[1.1] tracking-tight text-white sm:text-5xl lg:text-[3.5rem]">
                Your startup deserves the <span className="text-brand-400">perfect launchpad</span>
              </h1>
              <p className="mt-6 max-w-2xl mx-auto text-base leading-relaxed text-slate-300 sm:text-lg">
                Incubify connects founders with verified incubation centers, expert mentors, and a thriving ecosystem — everything you need to scale from idea to IPO.
              </p>
              <div className="mt-10 flex flex-wrap items-center justify-center gap-4">
                <Link to="/register" className="btn-primary px-6 py-3.5 shadow-glow bg-brand-500 hover:bg-brand-400">
                  Start Your Journey <ArrowRight className="h-4 w-4" />
                </Link>
              </div>

              <div className="mt-12 flex items-center justify-center gap-8 text-sm text-slate-400">
                <div className="flex items-center gap-2">
                  <CheckCircle2 className="h-4 w-4 text-brand-400" />
                  <span>500+ Centers</span>
                </div>
                <div className="flex items-center gap-2">
                  <CheckCircle2 className="h-4 w-4 text-brand-400" />
                  <span>1000+ Startups</span>
                </div>
                <div className="flex items-center gap-2">
                  <CheckCircle2 className="h-4 w-4 text-brand-400" />
                  <span>98% Satisfaction</span>
                </div>
              </div>
            </div>
          </div>
        </section>

        {/* Featured Centers Section */}
        <section id="featured" className="bg-white py-20">
          <div className="mx-auto max-w-7xl px-4 sm:px-6 lg:px-8">
            <div className="mb-12 text-center">
              <span className="text-xs font-bold uppercase tracking-[0.2em] text-brand-600">Featured Centers</span>
              <h2 className="mt-3 text-3xl font-extrabold text-slate-900 sm:text-4xl">Explore top incubation spaces</h2>
              <p className="mt-3 max-w-2xl mx-auto text-base text-slate-600">Handpicked centers with premium facilities, mentorship programs, and vibrant startup communities.</p>
            </div>

            <div className="grid gap-6 md:grid-cols-3">
              {centersLoading ? (
                Array.from({ length: 3 }).map((_, i) => (
                  <div key={i} className="card-hover overflow-hidden bg-white">
                    <div className="h-48 bg-slate-200 animate-pulse" />
                    <div className="p-5 space-y-3">
                      <div className="h-5 bg-slate-200 rounded animate-pulse w-3/4" />
                      <div className="h-4 bg-slate-100 rounded animate-pulse w-1/2" />
                      <div className="h-4 bg-slate-100 rounded animate-pulse w-full" />
                    </div>
                  </div>
                ))
              ) : featuredCenters.map((center, index) => (
                <article key={index} className="card-hover group overflow-hidden bg-white">
                  <div className="relative h-48 overflow-hidden bg-slate-100">
                    <img src={center.image} alt={center.name} className="h-full w-full object-cover transition duration-500 group-hover:scale-105" loading="lazy" />
                    <div className="absolute top-3 right-3 flex items-center gap-1 rounded-full bg-white/90 px-2.5 py-1 text-xs font-bold text-slate-700 backdrop-blur-sm">
                      <Star className="h-3 w-3 fill-amber-400 text-amber-400" />
                      {center.rating}
                    </div>
                  </div>
                  <div className="p-5">
                    <h3 className="text-base font-bold text-slate-900 group-hover:text-brand-700 transition-colors">{center.name}</h3>
                    <p className="mt-1 flex items-center gap-1 text-xs text-slate-500">
                      <MapPin className="h-3.5 w-3.5 shrink-0" />
                      {center.location}
                    </p>
                    <div className="mt-3 flex flex-wrap gap-1.5">
                      {center.tags.map((tag) => (
                        <span key={tag} className="rounded-full bg-brand-50 px-2.5 py-1 text-[11px] font-semibold text-brand-700 border border-brand-100">{tag}</span>
                      ))}
                    </div>
                    <div className="mt-4 flex items-center justify-between border-t border-slate-100 pt-3">
                      <div>
                        <p className="text-[11px] text-slate-500">Starting from</p>
                        <p className="text-sm font-extrabold text-slate-900">{center.price}<span className="text-xs font-medium text-slate-500">/yr</span></p>
                      </div>
                      <Link to="/register" className="inline-flex items-center gap-1.5 rounded-lg bg-brand-600 px-3 py-1.5 text-xs font-semibold text-white hover:bg-brand-700 transition-all">
                        View Details <ArrowRight className="h-3 w-3" />
                      </Link>
                    </div>
                  </div>
                </article>
              ))}
            </div>

            {!centersLoading && centers.length === 0 ? (
              <div className="mt-8 text-center text-sm text-slate-500">
                Showing default centers — no approved centers found in database yet.
              </div>
            ) : null}
          </div>
        </section>

        {/* Features Section */}
        <section id="features" className="bg-slate-50 py-20">
          <div className="mx-auto max-w-7xl px-4 sm:px-6 lg:px-8">
            <div className="mb-12 text-center">
              <span className="text-xs font-bold uppercase tracking-[0.2em] text-brand-600">Features</span>
              <h2 className="mt-3 text-3xl font-extrabold text-slate-900 sm:text-4xl">Everything you need in one platform</h2>
              <p className="mt-3 max-w-2xl mx-auto text-base text-slate-600">Streamlined tools for founders, partners, and administrators to manage incubation centers efficiently.</p>
            </div>
            <div className="grid gap-5 md:grid-cols-3">
              {[
                { icon: Search, title: "Smart Discovery", desc: "Filter centers by location, budget, facilities, and startup stage with intelligent search.", color: "text-brand-600 bg-brand-50" },
                { icon: CheckCircle2, title: "Seamless Requests", desc: "Apply to programs with a clean workflow — track pending, approved, and rejected requests.", color: "text-partner-600 bg-partner-50" },
                { icon: Shield, title: "Verified Partners", desc: "Every center goes through admin approval. Only trusted spaces reach founders.", color: "text-admin-600 bg-indigo-50" },
              ].map((item) => (
                <article key={item.title} className="card-hover group p-6 bg-white">
                  <span className={`inline-flex rounded-xl p-3 transition group-hover:scale-110 ${item.color}`}>
                    <item.icon className="h-5 w-5" />
                  </span>
                  <h3 className="mt-4 text-lg font-bold text-slate-900">{item.title}</h3>
                  <p className="mt-2 text-sm leading-relaxed text-slate-600">{item.desc}</p>
                </article>
              ))}
            </div>
          </div>
        </section>

        {/* How It Works */}
        <section id="how-it-works" className="bg-white py-20">
          <div className="mx-auto max-w-7xl px-4 sm:px-6 lg:px-8">
            <div className="mb-12 text-center">
              <span className="text-xs font-bold uppercase tracking-[0.2em] text-brand-600">How It Works</span>
              <h2 className="mt-3 text-3xl font-extrabold text-slate-900 sm:text-4xl">Simple 3-step process</h2>
            </div>
            <div className="grid gap-6 md:grid-cols-3">
              {[
                { step: "01", title: "Discover", desc: "Browse verified incubation centers and filter by your requirements.", icon: Search },
                { step: "02", title: "Request", desc: "Submit a booking request with your startup details and requirements.", icon: Zap },
                { step: "03", title: "Confirm", desc: "Get approved, complete payment, and start your incubation journey.", icon: CheckCircle2 },
              ].map((item) => (
                <div key={item.step} className="card-hover group relative p-6 bg-white">
                  <div className="mb-4 flex items-center gap-3">
                    <span className="flex h-10 w-10 items-center justify-center rounded-xl bg-brand-100 text-sm font-bold text-brand-700">{item.step}</span>
                    <item.icon className="h-5 w-5 text-slate-400" />
                  </div>
                  <h3 className="text-lg font-bold text-slate-900">{item.title}</h3>
                  <p className="mt-2 text-sm leading-relaxed text-slate-600">{item.desc}</p>
                </div>
              ))}
            </div>
          </div>
        </section>

        {/* Testimonials */}
        <section id="testimonials" className="bg-slate-50 py-20">
          <div className="mx-auto max-w-7xl px-4 sm:px-6 lg:px-8">
            <div className="mb-12 text-center">
              <span className="text-xs font-bold uppercase tracking-[0.2em] text-brand-600">Testimonials</span>
              <h2 className="mt-3 text-3xl font-extrabold text-slate-900 sm:text-4xl">What our founders say</h2>
            </div>
            <div className="grid gap-5 md:grid-cols-3">
              {[
                { name: "Priya Sharma", role: "Founder, TechStart", avatar: "https://api.dicebear.com/7.x/avataaars/svg?seed=Priya", quote: "Incubify helped us find the perfect space in just 3 days! The locality insights were a game-changer.", rating: 5 },
                { name: "Adarsh shukla", role: "Co-founder, GreenTech Labs", avatar: "https://api.dicebear.com/7.x/avataaars/svg?seed=Raj", quote: "The booking process was seamless, and the partner was super helpful. Couldn't ask for more!", rating: 4 },
                { name: "Utkarsh Jaiswal", role: "Entrepreneur, DesignHub", avatar: "https://api.dicebear.com/7.x/avataaars/svg?seed=Aisha", quote: "The recommendations were spot-on! Found exactly what we needed for our team of 8.", rating: 5 },
              ].map((testimonial, index) => (
                <article key={index} className="card-hover group p-6 bg-white">
                  <div className="flex items-center gap-1 mb-4">
                    {Array.from({ length: testimonial.rating }).map((_, i) => (<Star key={i} className="h-4 w-4 fill-amber-400 text-amber-400" />))}
                  </div>
                  <p className="text-sm text-slate-700 italic mb-4">"{testimonial.quote}"</p>
                  <div className="flex items-center gap-3">
                    <img src={testimonial.avatar} alt={testimonial.name} className="w-10 h-10 rounded-full border border-slate-200" loading="lazy" />
                    <div>
                      <h4 className="font-bold text-slate-900 text-sm">{testimonial.name}</h4>
                      <p className="text-xs text-slate-500">{testimonial.role}</p>
                    </div>
                  </div>
                </article>
              ))}
            </div>
          </div>
        </section>

        {/* CTA Section */}
        <section className="bg-white py-20">
          <div className="mx-auto max-w-7xl px-4 sm:px-6 lg:px-8">
            <div className="overflow-hidden rounded-3xl bg-gradient-to-br from-slate-900 via-slate-800 to-brand-900 px-6 py-14 text-white sm:px-10 relative">
              <div className="absolute inset-0 bg-[radial-gradient(circle_at_top_right,_rgba(255,255,255,0.1)_0%,_transparent_50%)]"></div>
              <div className="mx-auto max-w-3xl text-center relative">
                <h2 className="text-3xl font-extrabold sm:text-4xl">Ready to launch your startup?</h2>
                <p className="mt-4 text-slate-300">Join thousands of founders who discovered their ideal incubation space through Incubify.</p>
                <div className="mt-8 flex flex-wrap justify-center gap-3">
                  <Link to="/register" className="rounded-xl bg-brand-500 px-6 py-3 text-sm font-bold text-white shadow-lg transition hover:bg-brand-400 hover:shadow-xl hover:-translate-y-0.5">
                    Create Free Account
                  </Link>
                  <Link to="/login" className="rounded-xl border border-white/20 px-6 py-3 text-sm font-bold text-white transition hover:bg-white/10 hover:-translate-y-0.5">
                    Sign In
                  </Link>
                </div>
              </div>
            </div>
          </div>
        </section>
      </main>

      <footer className="border-t border-slate-200 bg-slate-50">
        <div className="mx-auto max-w-7xl px-4 py-8 sm:px-6 lg:px-8">
          <div className="flex flex-col items-center justify-between gap-4 md:flex-row">
            <div className="flex items-center gap-3">
              <img src={logo} alt="Incubify" className="h-8 w-8 object-contain" loading="lazy" />
              <p className="text-sm font-semibold text-slate-700">Incubify</p>
            </div>
            <p className="text-xs text-slate-500">Intelligent Incubation Center Discovery Platform · Powered by PostgreSQL</p>
            <p className="text-xs text-slate-400">© 2026 Incubify. All rights reserved.</p>
          </div>
        </div>
      </footer>
    </div>
  );
}

export default Home;